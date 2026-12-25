package io.github.maltenn.skyblockultimate.platform.world;

import static io.github.maltenn.skyblockultimate.core.world.MarkerMath.withAlpha;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.world.BarMesh;
import io.github.maltenn.skyblockultimate.core.world.MarkerLookRegistry;
import io.github.maltenn.skyblockultimate.core.world.MarkerMath;
import io.github.maltenn.skyblockultimate.core.world.RoundMesh;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.core.world.WorldShapeRegistry;
import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
import java.util.List;
import java.util.OptionalDouble;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.gizmos.GizmoPrimitives;
import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionfc;
import org.joml.Vector3f;

/**
 * Draws the {@link WorldShapeRegistry}'s shapes with the game's own gizmos (boxes, lines, text), so
 * there is no custom render pipeline to keep working across Minecraft's renderer changes and
 * shader packs. Gizmos are collected again every frame, so nothing lingers after a shape goes.
 */
public final class WorldShapeRenderer {
    private static final float LINE_WIDTH = 2.5f;
    /** Beams reach this high, above any SkyBlock island. */
    private static final double BEAM_TOP = 320;
    private static final double BEAM_HALF_WIDTH = 0.25;

    /** For the world-based game test, which is not on SkyBlock: draw shapes anywhere. */
    public static volatile boolean drawAnywhere;
    /** For the tests: draw block previews as if their textures had failed. */
    public static volatile boolean plainGhosts;
    /** For the tests: also draw the marks that cannot be on screen, to compare the pictures. */
    public static volatile boolean drawUnseen;
    private static volatile long frames;
    private static volatile int failures;
    private static volatile int unseen;

    private final WorldShapeRegistry shapes;
    private final MarkerLookRegistry looks;
    private final BooleanSupplier active;
    private final Supplier<Theme> theme;
    private GhostBlocks ghosts = new GhostBlocks();
    private ItemMarks icons;
    private GhostHeads heads = new GhostHeads();
    private final ShapeSight sight = new ShapeSight();

    /** @param active true while shapes may be drawn (on SkyBlock and in Hypixel's lobbies) */
    public WorldShapeRenderer(WorldShapeRegistry shapes, BooleanSupplier active) {
        this(shapes, null, () -> Themes.MODERN, active);
    }

    public WorldShapeRenderer(WorldShapeRegistry shapes, MarkerLookRegistry looks, Supplier<Theme> theme, BooleanSupplier active) {
        this.theme = theme;
        this.looks = looks;
        this.shapes = shapes;
        this.active = active;
    }

    /** @param stacks the picture of a SkyBlock item id, empty while it is not known */
    public WorldShapeRenderer icons(Function<String, ItemStack> stacks) {
        icons = new ItemMarks(stacks);
        return this;
    }

    public void register() {
        LevelRenderEvents.BEFORE_GIZMOS.register(this::draw);
        try {
            LevelRenderEvents.COLLECT_SUBMITS.register(this::ghosts);
            LevelRenderEvents.COLLECT_SUBMITS.register(this::icons);
        } catch (LinkageError | RuntimeException unavailable) {
            noGhosts(unavailable);
            noIcons(unavailable);
        }
    }

    /** The edge of an item and how far its centre is above the text, as parts of the text's scale. */
    private static final float ICON = 1.4f, ICON_ABOVE = .95f;

    private void icons(LevelSubmitContext context) {
        if (icons == null || !drawAnywhere && !active.getAsBoolean()) return;
        try {
            boolean any = false;
            var view = context.levelState().cameraRenderState;
            for (var group : shapes.tagged()) {
                MarkerLook look = looks == null ? MarkerLook.KEEP : looks.look(group.category());
                for (Shape shape : group.shapes()) {
                    if (!(shape instanceof Shape.Icon icon)) continue;
                    any = true;
                    Vec3 at = vec(icon.plain().position());
                    double d = at.distanceTo(view.pos);
                    if (!MarkerMath.shown(look, d) || !MarkerMath.labelShown(look, d)
                            || MarkerMath.labelAlpha(look, d) <= 0) continue;
                    float scale = TextGizmo.Style.forColorAndCentered(-1).scale() * MarkerMath.labelScale(look, d);
                    Vec3 centre = new Facing(view.orientation).at(at, 0, scale * ICON_ABOVE);
                    icons.submit(icon.itemId(), centre, scale * ICON, view.pos, view.orientation, context.poseStack(),
                            context.submitNodeCollector());
                }
            }
            if (!any) icons.forget();
        } catch (RuntimeException | LinkageError e) {
            noIcons(e);
        }
    }

    private void noIcons(Throwable failure) {
        icons = null;
        org.slf4j.LoggerFactory.getLogger("skyblockultimate").warn("Item marks as text this session", failure);
    }

    /** What the gizmo pass draws of an icon: the text under it, or the whole label without a picture. */
    private Shape.Label text(Shape.Icon icon) {
        return icons != null && icons.drawable(icon.itemId()) ? icon.marked() : icon.plain();
    }

    /** Block textures have a pass of their own. When it fails for any reason the gizmo pass fills boxes instead. */
    private void ghosts(LevelSubmitContext context) {
        heads(context);
        if (ghosts == null || plainGhosts || !drawAnywhere && !active.getAsBoolean()) return;
        try {
            boolean any = false;
            for (var group : shapes.tagged()) {
                for (Shape shape : group.shapes()) {
                    if (shape instanceof Shape.Ghost ghost) {
                        any = true;
                        ghosts.submit(ghost, context.levelState().cameraRenderState.pos, context.poseStack(),
                                context.submitNodeCollector());
                    }
                }
            }
            if (!any) ghosts.forget();
        } catch (RuntimeException | LinkageError e) {
            noGhosts(e);
        }
    }

    /** Apart from the blocks, so that one failing does not take the other with it. */
    private void heads(LevelSubmitContext context) {
        if (heads == null || plainGhosts || !drawAnywhere && !active.getAsBoolean()) return;
        try {
            for (var group : shapes.tagged()) {
                for (Shape shape : group.shapes()) {
                    if (shape instanceof Shape.GhostHead head) {
                        heads.submit(head, context.levelState().cameraRenderState.pos, context.poseStack(),
                                context.submitNodeCollector());
                    }
                }
            }
        } catch (RuntimeException | LinkageError e) {
            heads = null;
            org.slf4j.LoggerFactory.getLogger("skyblockultimate").warn("Head previews without skins this session", e);
        }
    }

    private void ghostHead(Shape.GhostHead head) {
        boolean drawn = heads != null && !plainGhosts && heads.loaded(head.texture());
        GizmoStyle style = drawn ? GizmoStyle.stroke(head.argb(), 1.5f)
                : GizmoStyle.strokeAndFill(head.argb(), LINE_WIDTH, withAlpha(head.argb(), 0.25f));
        AABB box = aabb(Shape.GhostHead.HEAD).inflate(.03);
        for (var cell : head.corners()) Gizmos.cuboid(box.move(cell.x(), cell.y(), cell.z()), style);
    }

    private void noGhosts(Throwable failure) {
        ghosts = null;
        org.slf4j.LoggerFactory.getLogger("skyblockultimate").warn("Block previews without textures this session", failure);
    }

    private void ghost(Shape.Ghost ghost) {
        boolean textured = ghosts != null && !plainGhosts && ghosts.textured(ghost);
        GizmoStyle style = textured ? GizmoStyle.stroke(ghost.argb(), 1.5f)
                : GizmoStyle.strokeAndFill(ghost.argb(), LINE_WIDTH, withAlpha(ghost.argb(), 0.25f));
        for (var cell : ghost.corners()) {
            for (Box part : ghost.boxes()) {
                box(aabb(part).inflate(textured ? -.002 : -.01).move(cell.x(), cell.y(), cell.z()), style);
            }
        }
    }

    private static GizmoProperties box(AABB box, GizmoStyle style) {
        return Gizmos.addGizmo(new BoxGizmo(box, style));
    }

    private static void quad(Shape.Quad q, int color) {
        Vec3 a = vec(q.a()), b = vec(q.b()), c = vec(q.c()), d = vec(q.d());
        Gizmos.addGizmo((out, alpha) -> {
            int argb = afterSky(withAlpha(color, alpha));
            out.addQuad(a, b, c, d, argb);
            out.addQuad(d, c, b, a, argb);
        });
    }

    /** From this frame's place of the player. */
    private static void guide(Shape.Guide guide, int color, float width, boolean throughWalls) {
        var client = Minecraft.getInstance();
        if (client.player == null) return;
        Vec3 at = client.player.getPosition(client.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        var feet = new io.github.maltenn.skyblockultimate.api.world.Vec3(at.x, at.y, at.z);
        onTop(Gizmos.line(vec(guide.start(feet)), vec(guide.end(feet)), color, width), throughWalls);
    }

    private void draw(LevelSubmitContext context) {
        try {
            if (!drawAnywhere && !active.getAsBoolean()) {
                return;
            }
            shapes.setSafeColors(theme.get().safeColors());
            List<WorldShapeRegistry.Tagged> all = shapes.tagged();
            if (all.isEmpty()) {
                return;
            }
            var view = context.levelState().cameraRenderState;
            Vec3 camera = view.pos;
            Facing facing = new Facing(view.orientation);
            look(context.levelState());
            int left = 0;
            for (int i = 0; i < all.size(); i++) {
                var group = all.get(i);
                MarkerLook look = looks == null ? MarkerLook.KEEP : looks.look(group.category());
                if (group.living()) look = MarkerMath.living(look);
                var batch = group.shapes();
                for (int k = 0; k < batch.size(); k++) {
                    if (!sight.sees(batch.get(k), look)) {
                        left++;
                        continue;
                    }
                    if (look == MarkerLook.KEEP && group.target() == null) draw(batch.get(k), camera, facing);
                    else draw(batch.get(k), camera, facing, look, group.target());
                }
            }
            unseen = left;
            frames++;
        } catch (RuntimeException | LinkageError e) {
            // Drawing must never take the game down; three reports are enough to find the cause.
            if (failures++ < 3) {
                org.slf4j.LoggerFactory.getLogger("skyblockultimate").error("Could not draw world shapes", e);
            }
        }
    }

    /** A hit, dying, a portal and nausea turn or stretch the whole picture after the camera is placed. */
    private void look(LevelRenderState level) {
        var view = level.cameraRenderState;
        var eyes = view.entityRenderState;
        var player = level.playerRenderState;
        if (drawUnseen || eyes.hurtTime > 0 || eyes.isDeadOrDying || player.portalEffectIntensity > 0 || player.nauseaEffectIntensity > 0) {
            sight.everything();
        } else {
            sight.from(view.projectionMatrix, view.viewRotationMatrix, view.pos.x, view.pos.y, view.pos.z);
        }
    }

    /** Shapes the last frame left out because they were outside the view. */
    public static int unseen() {
        return unseen;
    }

    /** Frames in which at least one shape was drawn, for the tests. */
    public static long frames() {
        return frames;
    }

    /** Frames whose drawing failed. */
    public static int failures() {
        return failures;
    }

    /** Where right, up and towards the player are on screen this frame, for shapes that face the player. */
    private static final class Facing {
        final Vec3 right, up, near;

        Facing(Quaternionfc orientation) {
            right = turned(orientation, 1, 0, 0);
            up = turned(orientation, 0, 1, 0);
            near = turned(orientation, 0, 0, 1);
        }

        private static Vec3 turned(Quaternionfc orientation, float x, float y, float z) {
            var v = orientation.transform(new Vector3f(x, y, z));
            return new Vec3(v.x(), v.y(), v.z());
        }

        Vec3 at(Vec3 from, double x, double y) {
            return from.add(right.x * x + up.x * y, right.y * x + up.y * y, right.z * x + up.z * y);
        }
    }

    /** One gizmo per bar. A pixel of the game font is a sixteenth of the text's scale in blocks. */
    private void bar(Shape.Bar bar, Vec3 camera, Facing facing) {
        Vec3 at = vec(bar.position());
        double scale = BarMesh.scale(bar.marked(), at.distanceTo(camera));
        float text = (float) (BarMesh.HEIGHT * scale * 2);
        Theme colors = theme.get();
        Gizmos.addGizmo((out, alpha) -> {
            BarMesh.build(bar.fill(), bar.argb(), bar.marked(), colors, (left, bottom, right, top, argb) ->
                    out.addQuad(facing.at(at, left * scale, top * scale), facing.at(at, left * scale, bottom * scale),
                            facing.at(at, right * scale, bottom * scale), facing.at(at, right * scale, top * scale),
                            afterSky(withAlpha(argb, alpha))));
            if (bar.text().isEmpty()) return;
            Vec3 start = facing.at(at, (BarMesh.WIDTH / 2 + 0.05) * scale, text / 16 * 3.5);
            shadowed(out, start, bar.text(), new TextGizmo.Style(withAlpha(bar.argb() | 0xFF000000, alpha), text,
                    OptionalDouble.of(0)), facing);
        });
    }

    /** The game draws opaque quads before the sky, which then covers them. One step less than opaque goes after it. */
    private static int afterSky(int argb) {
        return argb >>> 24 == 0xFF ? argb & 0xFFFFFF | 0xFE000000 : argb;
    }

    /** The game's marker text has no shadow, so the same text goes one font pixel down and right behind it. */
    private static void shadowed(GizmoPrimitives out, Vec3 at, String text, TextGizmo.Style style, Facing facing) {
        double pixel = style.scale() / 16;
        int color = style.color();
        int dark = color & 0xFF000000 | (color >> 2 & 0x3F3F3F);
        out.addText(facing.at(at, pixel, -pixel).subtract(facing.near.scale(pixel * .2)), text,
                new TextGizmo.Style(dark, style.scale(), style.adjustLeft()));
        out.addText(at, text, style);
    }

    /** Reduced motion shows a mark where it is going instead of on its way there. */
    private static Box at(Shape.Slide slide) {
        return HudHost.calm() ? slide.to() : slide.at(System.currentTimeMillis());
    }

    private void draw(Shape shape, Vec3 camera, Facing facing) {
        switch (shape) {
            case Shape.Outline o -> {
                AABB box = aabb(o.box());
                GizmoStyle style = o.filled()
                        ? GizmoStyle.strokeAndFill(o.argb(), LINE_WIDTH, withAlpha(o.argb(), 0.25f))
                        : GizmoStyle.stroke(o.argb(), LINE_WIDTH);
                onTop(box(box, style), o.throughWalls());
            }
            case Shape.Slide s -> draw(new Shape.Outline(at(s), s.argb(), s.filled(), false),
                    camera, facing);
            case Shape.Line l -> onTop(Gizmos.line(vec(l.from()), vec(l.to()), l.argb(), LINE_WIDTH), l.throughWalls());
            case Shape.Beam b -> {
                AABB column = new AABB(b.base().x() - BEAM_HALF_WIDTH, b.base().y(), b.base().z() - BEAM_HALF_WIDTH,
                        b.base().x() + BEAM_HALF_WIDTH, Math.max(BEAM_TOP, b.base().y() + 1), b.base().z() + BEAM_HALF_WIDTH);
                // Drawn over blocks: a beam is for finding a place from afar, and in the 2026-12-17
                // playtest a building in front hid the whole column, so no beam showed at all.
                onTop(box(column, GizmoStyle.strokeAndFill(withAlpha(b.argb(), 0.8f), 1.5f,
                        withAlpha(b.argb(), 0.35f))), true);
            }
            case Shape.Label t -> {
                Vec3 at = vec(t.position());
                double distance = at.distanceTo(camera);
                String text = t.showDistance() ? t.text() + " (" + Math.round(distance) + "m)" : t.text();
                float scale = labelScale(distance);
                TextGizmo.Style style = TextGizmo.Style.forColorAndCentered(t.argb());
                TextGizmo.Style sized = style.withScale(style.scale() * scale);
                onTop(Gizmos.billboardText(text, at, sized), t.throughWalls());
            }
            case Shape.Tag t -> tag(t, camera, facing);
            case Shape.Round r -> round(r, r.argb(), LINE_WIDTH);
            case Shape.Arc a -> arc(a, a.argb(), LINE_WIDTH);
            case Shape.Lead l -> lead(l, l.argb(), LINE_WIDTH);
            case Shape.Bar b -> bar(b, camera, facing);
            case Shape.Guide g -> guide(g, g.argb(), LINE_WIDTH, g.throughWalls());
            case Shape.Quad q -> quad(q, q.argb());
            case Shape.Ghost g -> ghost(g);
            case Shape.Icon i -> draw(text(i), camera, facing);
            case Shape.GhostHead h -> ghostHead(h);
        }
    }

    /** Blocks between two points of a drawn arc, and how far beside the eyes it starts. */
    private static final double ARC_STEP = 0.5, ARC_START = 2, ARC_SIDE = 0.12;

    /** From this frame's eyes and look, so the path does not trail behind a turning player. */
    private static void arc(Shape.Arc arc, int color, float width) {
        var client = Minecraft.getInstance();
        if (client.player == null || arc.reach() <= ARC_START) return;
        float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 eye = client.player.getEyePosition(partial);
        Vec3 look = client.player.getViewVector(partial);
        // Seen exactly along itself a path is a single dot. It starts beside the eyes and ends on the real spot.
        Vec3 side = look.cross(new Vec3(0, 1, 0));
        side = side.lengthSqr() < 1e-4 ? Vec3.ZERO : side.normalize().scale(ARC_SIDE);
        double reach = arc.reach();
        Vec3 previous = null;
        for (double at = ARC_START; ; at = Math.min(at + ARC_STEP, reach)) {
            Vec3 next = eye.add(look.scale(at)).add(0, -arc.drop(at), 0).add(side.scale(1 - at / reach));
            if (previous != null) {
                // Thinner and fainter with distance, so it does not cover what it points at.
                float far = (float) (at / reach);
                Gizmos.line(previous, next, withAlpha(color, 1 - .5f * far), width * (1.4f - .7f * far));
            }
            previous = next;
            if (at >= reach) return;
        }
    }

    private static void lead(Shape.Lead lead, int color, float width) {
        var client = Minecraft.getInstance();
        if (client.player == null) return;
        float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 start = client.player.getEyePosition(partial).add(client.player.getViewVector(partial).scale(1.5));
        Gizmos.line(start, vec(lead.to()), color, width);
    }

    /** One gizmo for the whole shape, so a sphere is not hundreds of them. */
    private static void round(Shape.Round shape, int color, float width) {
        Vec3 c = vec(shape.center());
        double r = shape.radius();
        if (shape.sphere()) {
            Gizmos.addGizmo((out, alpha) -> {
                int stroke = withAlpha(color, alpha);
                for (int l = 0; l < RoundMesh.loops(); l++) {
                    double[] loop = RoundMesh.loop(l);
                    Vec3 previous = c.add(loop[0] * r, loop[1] * r, loop[2] * r);
                    for (int i = 3; i < loop.length; i += 3) {
                        Vec3 next = c.add(loop[i] * r, loop[i + 1] * r, loop[i + 2] * r);
                        out.addLine(previous, next, stroke, width);
                        previous = next;
                    }
                }
            });
            return;
        }
        Gizmos.addGizmo((out, alpha) -> {
            int stroke = withAlpha(color, alpha);
            var edge = new Vec3[RoundMesh.segments() + 1];
            for (int i = 0; i < edge.length; i++) {
                edge[i] = c.add(RoundMesh.edgeX(i) * r, 0, RoundMesh.edgeZ(i) * r);
            }
            out.addTriangleFan(edge, withAlpha(color, 0.25f * alpha));
            for (int i = 1; i < edge.length; i++) out.addLine(edge[i - 1], edge[i], stroke, width);
        });
    }

    /**
     * The same size on screen from 2 to 64 blocks: far labels stay readable and near ones do not fill the
     * screen (Marc's 2026-12-21 playtest, a Hideonleaf label up close).
     */
    static float labelScale(double distance) {
        return MarkerMath.labelScale(MarkerLook.KEEP, distance);
    }

    private static void onTop(GizmoProperties properties, boolean throughWalls) {
        if (throughWalls) {
            properties.setAlwaysOnTop();
        }
    }

    private static AABB aabb(Box box) {
        return new AABB(box.min().x(), box.min().y(), box.min().z(), box.max().x(), box.max().y(), box.max().z());
    }

    private static Vec3 vec(io.github.maltenn.skyblockultimate.api.world.Vec3 v) {
        return new Vec3(v.x(), v.y(), v.z());
    }

    private void draw(Shape shape, Vec3 camera, Facing facing, MarkerLook look, Tone target) {
        float width = MarkerMath.width(look, LINE_WIDTH);
        switch (shape) {
            case Shape.Outline o -> {
                if (!MarkerMath.boxShown(look)) return;
                Box box = o.box();
                AABB bounds = aabb(box);
                double d = distance(camera, (box.min().x() + box.max().x()) * .5,
                        (box.min().y() + box.max().y()) * .5, (box.min().z() + box.max().z()) * .5);
                if (!MarkerMath.shown(look, d)) return;
                int argb = target == null ? o.argb() : theme.get().color(target.color());
                int stroke = withAlpha(argb, MarkerMath.alpha(look, d, false));
                if ((stroke >>> 24) == 0) return;
                GizmoStyle style = MarkerMath.filled(look, o.filled())
                        ? GizmoStyle.strokeAndFill(stroke, width,
                                withAlpha(argb, .25f * MarkerMath.alpha(look, d, true)))
                        : GizmoStyle.stroke(stroke, width);
                onTop(box(bounds, style), target == null && MarkerMath.throughWalls(look, o.throughWalls()));
            }
            case Shape.Slide s -> draw(new Shape.Outline(at(s), s.argb(), s.filled(), false),
                    camera, facing, look, target);
            case Shape.Beam b -> {
                var base = b.base();
                double d = distance(camera, base.x(), base.y(), base.z());
                if (!MarkerMath.shown(look, d) || !MarkerMath.beamShown(look, d)) return;
                float alpha = MarkerMath.alpha(look, d, true);
                int stroke = withAlpha(b.argb(), .8f * alpha);
                if ((stroke >>> 24) == 0) return;
                AABB column = new AABB(base.x() - BEAM_HALF_WIDTH, base.y(), base.z() - BEAM_HALF_WIDTH,
                        base.x() + BEAM_HALF_WIDTH, MarkerMath.beamTop(look, base.y()), base.z() + BEAM_HALF_WIDTH);
                onTop(box(column, GizmoStyle.strokeAndFill(stroke, MarkerMath.width(look, 1.5f),
                        withAlpha(b.argb(), .35f * alpha))), true);
            }
            case Shape.Label t -> {
                Vec3 at = vec(t.position());
                double d = at.distanceTo(camera);
                if (!MarkerMath.shown(look, d) || !MarkerMath.labelShown(look, d)) return;
                int argb = target == null ? t.argb() : theme.get().color(target.text());
                int color = withAlpha(argb, MarkerMath.labelAlpha(look, d));
                if ((color >>> 24) == 0) return;
                String text = MarkerMath.distanceText(look, t.showDistance())
                        ? t.text() + " (" + Math.round(d) + "m)" : t.text();
                TextGizmo.Style style = TextGizmo.Style.forColorAndCentered(color);
                TextGizmo.Style sized = style.withScale(style.scale() * MarkerMath.labelScale(look, d));
                onTop(look.labelShadow() ? Gizmos.addGizmo((out, alpha) -> shadowed(out, at, text, sized, facing))
                        : Gizmos.billboardText(text, at, sized), target == null && MarkerMath.throughWalls(look, t.throughWalls()));
            }
            case Shape.Tag t -> tag(t, camera, facing);
            case Shape.Round r -> {
                double d = distance(camera, r.center().x(), r.center().y(), r.center().z());
                int color = withAlpha(r.argb(), MarkerMath.alpha(look, d, false));
                if (MarkerMath.shown(look, d) && (color >>> 24) != 0) round(r, color, width);
            }
            case Shape.Arc a -> {
                int color = withAlpha(a.argb(), MarkerMath.alpha(look, 0, false));
                if ((color >>> 24) != 0) arc(a, color, width);
            }
            case Shape.Lead l -> {
                int color = withAlpha(l.argb(), MarkerMath.alpha(look, 0, false));
                if ((color >>> 24) != 0) lead(l, color, width);
            }
            case Shape.Bar b -> bar(b, camera, facing);
            case Shape.Icon i -> draw(text(i), camera, facing, look, target);
            case Shape.Ghost g -> ghost(g);
            case Shape.GhostHead h -> ghostHead(h);
            case Shape.Quad q -> {
                double d = distance(camera, (q.a().x() + q.c().x()) * .5, (q.a().y() + q.c().y()) * .5,
                        (q.a().z() + q.c().z()) * .5);
                int color = withAlpha(q.argb(), MarkerMath.alpha(look, d, true));
                if (MarkerMath.shown(look, d) && (color >>> 24) != 0) quad(q, color);
            }
            case Shape.Guide g -> {
                int color = withAlpha(g.argb(), MarkerMath.alpha(look, 0, false));
                if ((color >>> 24) != 0) guide(g, color, width, MarkerMath.throughWalls(look, g.throughWalls()));
            }
            case Shape.Line l -> {
                int color = withAlpha(l.argb(), MarkerMath.alpha(look, 0, false));
                if ((color >>> 24) == 0) return;
                onTop(Gizmos.line(vec(l.from()), vec(l.to()), color, width),
                        MarkerMath.throughWalls(look, l.throughWalls()));
            }
        }
    }

    /** Over where the entity is drawn in this frame. */
    private void tag(Shape.Tag tag, Vec3 camera, Facing facing) {
        var client = Minecraft.getInstance();
        var entity = client.level == null ? null : client.level.getEntity(tag.entityId());
        if (entity == null || entity.isRemoved() || entity.isInvisible()) return;
        Vec3 at = entity.getPosition(client.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        draw(new Shape.Label(new io.github.maltenn.skyblockultimate.api.world.Vec3(at.x, at.y + tag.up(), at.z),
                tag.text(), tag.argb(), false, false), camera, facing);
    }

    private static double distance(Vec3 camera, double x, double y, double z) {
        double dx = x - camera.x();
        double dy = y - camera.y();
        double dz = z - camera.z();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
