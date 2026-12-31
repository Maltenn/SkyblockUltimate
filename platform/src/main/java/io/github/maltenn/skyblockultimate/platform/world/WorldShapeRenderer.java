package io.github.maltenn.skyblockultimate.platform.world;

import static io.github.maltenn.skyblockultimate.core.world.MarkerMath.withAlpha;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Ground;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.world.BarMesh;
import io.github.maltenn.skyblockultimate.core.world.GuideDots;
import io.github.maltenn.skyblockultimate.core.world.MarkFades;
import io.github.maltenn.skyblockultimate.core.world.MarkerLookRegistry;
import io.github.maltenn.skyblockultimate.core.world.MarkerMath;
import io.github.maltenn.skyblockultimate.core.world.RoundMesh;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.core.world.WorldShapeRegistry;
import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.DebugView;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TabListStyle;
import io.github.maltenn.skyblockultimate.platform.ui.Sizes;
import java.util.List;
import java.util.OptionalDouble;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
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
    /** A line on the ground is seen at a flat angle and has no second line beside it, as a box has. */
    private static final float LEAD_WIDTH = 3.5f;
    /** The dark rim of a line, on both sides together, and how strong it is. */
    private static final float RIM_WIDTH = 2.5f, RIM_ALPHA = .55f;
    private static final int RIM = 0x07061A;
    /** Beams reach this high, above any SkyBlock island. */
    private static final double BEAM_TOP = 320;
    /** Half a beam, and its paler middle as a share of it. It is never thinner than this many pixels, half of it. */
    private static final double BEAM_HALF_WIDTH = 0.1, BEAM_CORE = .4, BEAM_LEAST = 1.5;
    /** A beam is strongest at its foot and half as strong this far up; in between it changes in so many steps. */
    private static final double BEAM_FADES = 60;
    private static final int BEAM_STEPS = 10;
    private static final float BEAM_ALPHA = .85f, BEAM_CORE_ALPHA = .5f;
    /** A leap or an unknown stretch beside dots. */
    private static final float THIN_WIDTH = 2;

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
    private final MarkFades fades = new MarkFades();
    private BooleanSupplier still = () -> false;
    private ItemMarks icons;
    private GhostHeads heads = new GhostHeads();
    private final ShapeSight sight = new ShapeSight();
    private final GroundDots dots = new GroundDots();
    private Supplier<String> style = () -> "dots";
    private Runnable pickedUp = () -> { };
    private boolean dotsNow = true, pickup;
    private Object world;
    /** Dots of a trail picked up since the start, for the tests, and how many hang there now. */
    private static volatile int collected, hanging;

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

    /** @param reduced true while nothing should move or fade */
    public WorldShapeRenderer still(BooleanSupplier reduced) {
        still = reduced;
        return this;
    }

    /**
     * @param look how guide lines are drawn: {@code dots} on the ground, {@code pickup} for dots to pick up, else lines
     * @param picked runs in a frame in which the player picked some up
     */
    public WorldShapeRenderer guides(Supplier<String> look, Runnable picked) {
        style = look;
        pickedUp = picked;
        return this;
    }

    public static int collected() {
        return collected;
    }

    public static int hanging() {
        return hanging;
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
            Facing facing = facing(view);
            for (var group : shapes.tagged()) {
                MarkerLook look = looks == null ? MarkerLook.KEEP : looks.look(group.category());
                for (Shape shape : group.shapes()) {
                    if (!(shape instanceof Shape.Icon icon)) continue;
                    any = true;
                    Vec3 at = vec(icon.plain().position());
                    double d = at.distanceTo(view.pos);
                    if (!MarkerMath.shown(look, d) || !MarkerMath.labelShown(look, d)
                            || MarkerMath.labelAlpha(look, d) <= 0) continue;
                    double depth = facing.depth(at);
                    double pixel = MarkerMath.labelPixels(look, d, facing.focal, facing.height) * depth / facing.focal;
                    float scale = (float) (16 * pixel);
                    Vec3 centre = facing.at(at, 0, lift(pixel) + scale * ICON_ABOVE);
                    if (facing.covered(centre, scale, scale)) continue;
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

    /** This frame's place of the player, or null. */
    private static io.github.maltenn.skyblockultimate.api.world.Vec3 feet() {
        var client = Minecraft.getInstance();
        if (client.player == null) return null;
        Vec3 at = client.player.getPosition(client.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        return new io.github.maltenn.skyblockultimate.api.world.Vec3(at.x, at.y, at.z);
    }

    /** Whether dots stand for the stretch from the player to a way. */
    private boolean dotted(Shape.Guide guide) {
        return dotsNow && guide.ground() != null && guide.ground() != Ground.LEAP;
    }

    /** How wide a line is: thin beside dots, where it only says the direction. */
    private float leadWidth(Ground ground) {
        return (dotsNow && ground == Ground.LEAP ? THIN_WIDTH : LEAD_WIDTH) * Sizes.of(Sizes.GUIDE_LINE);
    }

    private static void guide(Shape.Guide guide, int color, float width, boolean throughWalls) {
        var feet = feet();
        if (feet == null) return;
        onTop(Gizmos.line(vec(guide.start(feet)), vec(guide.end(feet)), afterSky(color), width), throughWalls);
    }

    /** The player's look for a group; walls hide what is alive in every look. */
    private MarkerLook look(WorldShapeRegistry.Tagged group) {
        MarkerLook look = looks == null ? MarkerLook.KEEP : looks.look(group.category());
        return group.living() ? MarkerMath.living(look) : look;
    }

    /** Dark rims under every line first, so a bend of a path does not put one on the piece before it. */
    void rims(List<WorldShapeRegistry.Tagged> all) {
        for (int i = 0; i < all.size(); i++) {
            var group = all.get(i);
            MarkerLook look = look(group);
            var batch = group.shapes();
            for (int k = 0; k < batch.size(); k++) {
                if (!sight.sees(batch.get(k), look)) continue;
                if (batch.get(k) instanceof Shape.Line step) {
                    int rim = rim(step.argb(), look);
                    if (rim >>> 24 == 0 || dotsNow && GuideDots.step(step)) continue;
                    var l = GuideDots.dash(step);
                    float width = MarkerMath.width(look, leadWidth(step.ground())) + RIM_WIDTH;
                    onTop(Gizmos.line(vec(l.from()), vec(l.to()), rim, width), MarkerMath.throughWalls(look, l.throughWalls()));
                } else if (batch.get(k) instanceof Shape.Guide g && !dotted(g)) {
                    int rim = rim(g.argb(), look);
                    float width = MarkerMath.width(look, leadWidth(g.ground())) + RIM_WIDTH;
                    if (rim >>> 24 != 0) guide(g, rim, width, MarkerMath.throughWalls(look, g.throughWalls()));
                }
            }
        }
    }

    /** As faint as its line is. */
    private static int rim(int argb, MarkerLook look) {
        return withAlpha(argb & 0xFF000000 | RIM, RIM_ALPHA * MarkerMath.alpha(look, 0, false));
    }

    private void draw(LevelSubmitContext context) {
        try {
            if (!drawAnywhere && !active.getAsBoolean()) {
                dots.noPellets();
                return;
            }
            String guides = style.get();
            dotsNow = !guides.equals("line");
            pickup = guides.equals("pickup");
            shapes.setSafeColors(theme.get().safeColors());
            List<WorldShapeRegistry.Tagged> all = fades.of(shapes.tagged(), System.nanoTime() / 1e6, still.getAsBoolean());
            var view = context.levelState().cameraRenderState;
            Vec3 camera = view.pos;
            if (all.isEmpty()) {
                pellets(camera, view);
                return;
            }
            Facing facing = facing(view);
            sight.picture(facing.focal, facing.height);
            look(context.levelState());
            dots.frame();
            GroundDots.size(Sizes.of(Sizes.GUIDE_LINE));
            rims(all);
            int left = 0;
            for (int i = 0; i < all.size(); i++) {
                var group = all.get(i);
                MarkerLook look = look(group);
                var batch = group.shapes();
                for (int k = 0; k < batch.size(); k++) {
                    if (dotsNow && GuideDots.step(batch.get(k))) {
                        k = dots(batch, k, look, camera, facing) - 1;
                        continue;
                    }
                    if (!sight.sees(batch.get(k), look)) {
                        left++;
                        continue;
                    }
                    if (look == MarkerLook.KEEP && group.target() == null) draw(batch.get(k), camera, facing);
                    else draw(batch.get(k), camera, facing, look, group.target());
                }
            }
            pellets(camera, view);
            unseen = left;
            frames++;
        } catch (RuntimeException | LinkageError e) {
            // Drawing must never take the game down; three reports are enough to find the cause.
            if (failures++ < 3) {
                org.slf4j.LoggerFactory.getLogger("skyblockultimate").error("Could not draw world shapes", e);
            }
        }
    }

    /** The dots to pick up, once every stretch of this frame is known. */
    private void pellets(Vec3 camera, CameraRenderState view) {
        Object now = Minecraft.getInstance().level;
        if (!pickup || now != world) dots.noPellets();
        world = now;
        var feet = feet();
        if (!pickup || feet == null) return;
        var o = view.orientation;
        int picked = dots.pellets(feet, still.getAsBoolean(), camera, Facing.turned(o, 1, 0, 0), Facing.turned(o, 0, 1, 0), Facing.turned(o, 0, 0, 1));
        hanging = dots.pellets().pellets().size();
        if (picked == 0) return;
        collected += picked;
        pickedUp.run();
    }

    /** One gizmo for a whole stretch of a way. Returns where the group goes on after it. */
    private int dots(List<Shape> batch, int from, MarkerLook look, Vec3 camera, Facing facing) {
        var first = (Shape.Line) batch.get(from);
        int to = from + 1;
        while (to < batch.size() && GuideDots.step(batch.get(to)) && ((Shape.Line) batch.get(to)).argb() == first.argb()) to++;
        boolean last = true;
        for (int i = to; i < batch.size() && last; i++) last = !GuideDots.step(batch.get(i));
        int color = withAlpha(first.argb(), MarkerMath.alpha(look, 0, false));
        boolean walls = MarkerMath.throughWalls(look, first.throughWalls());
        if (color >>> 24 == 0) return to;
        if (pickup) dots.offer(batch, from, to, last, color, walls);
        else onTop(dots.draw(batch, from, to, last, color, camera, facing.right, facing.up, facing.near), walls);
        return to;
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

    private static Facing facing(CameraRenderState view) {
        var window = Minecraft.getInstance().getWindow();
        return new Facing(view.orientation, view.pos, view.projectionMatrix.m11(), window.getWidth(), window.getHeight());
    }

    /** Where right, up and towards the player are on screen this frame, for shapes that face the player. */
    private static final class Facing {
        final Vec3 right, up, near, camera;
        /** Screen pixels of one block one block away, and the size of the picture. */
        final double focal;
        final int width, height;
        /** The open tab list and F3 boards in screen pixels. They are see-through, so nothing that is read stands under them. */
        final List<Rect> lists = lists();

        Facing(Quaternionfc orientation, Vec3 camera, float zoom, int width, int height) {
            this.camera = camera;
            this.width = width;
            this.height = height;
            focal = Math.max(1, Math.abs(zoom) * height / 2);
            right = turned(orientation, 1, 0, 0);
            up = turned(orientation, 0, 1, 0);
            near = turned(orientation, 0, 0, 1);
        }

        private static Vec3 turned(Quaternionfc orientation, float x, float y, float z) {
            var v = orientation.transform(new Vector3f(x, y, z));
            return new Vec3(v.x(), v.y(), v.z());
        }

        private static List<Rect> lists() {
            Rect panel = TabListStyle.panel();
            List<Rect> open = panel != null ? List.of(panel) : DebugView.places();
            if (open.isEmpty()) return open;
            float scale = Minecraft.getInstance().getWindow().getGuiScale();
            return open.stream().map(at -> new Rect(at.x() * scale, at.y() * scale, at.width() * scale, at.height() * scale)).toList();
        }

        /** Whether something this many blocks wide and high around that place touches one of {@link #lists}. */
        boolean covered(Vec3 middle, double wide, double high) {
            if (lists.isEmpty()) return false;
            double block = focal / depth(middle);
            Vec3 seen = middle.subtract(camera);
            double x = seen.dot(right) * block + width / 2.0, y = height / 2.0 - seen.dot(up) * block;
            Rect label = new Rect((float) (x - wide * block / 2), (float) (y - high * block / 2), (float) (wide * block), (float) (high * block));
            for (Rect list : lists) {
                if (list.intersects(label)) return true;
            }
            return false;
        }

        /** Blocks in front of the eyes, not along the line of sight, so text beside the middle is no larger. */
        double depth(Vec3 at) {
            return Math.max(.1, -at.subtract(camera).dot(near));
        }

        /**
         * The same place on the screen, but close to the eyes: the game's fog swallows text from the far end on, which
         * turned the outer letters of a name at the edge of the screen as dark as a cave. Only for text that walls do
         * not hide. Nearer names stay in front of farther ones.
         */
        Vec3 beforeFog(Vec3 at) {
            return camera.add(at.subtract(camera).scale(MarkerMath.beforeFog(depth(at))));
        }

        /** The same place moved by less than a pixel, so that a corner there lies on whole screen pixels. */
        Vec3 onPixel(Vec3 at) {
            double block = focal / depth(at);
            Vec3 seen = at.subtract(camera);
            double x = seen.dot(right) * block + width / 2.0, y = height / 2.0 - seen.dot(up) * block;
            return at(at, (Math.round(x) - x) / block, (y - Math.round(y)) / block);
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
        // The bar and the number beside it.
        double wide = BarMesh.WIDTH * scale + (bar.text().isEmpty() ? 0 : 2 * (text + WorldFont.width(bar.text(), 1) * text / 16));
        if (facing.covered(at, wide, text)) return;
        Theme colors = theme.get();
        Gizmos.addGizmo((out, alpha) -> {
            BarMesh.build(bar.fill(), bar.argb(), bar.marked(), colors, (left, bottom, right, top, argb) ->
                    out.addQuad(facing.at(at, left * scale, top * scale), facing.at(at, left * scale, bottom * scale),
                            facing.at(at, right * scale, bottom * scale), facing.at(at, right * scale, top * scale),
                            afterSky(withAlpha(argb, alpha))));
            if (bar.text().isEmpty()) return;
            Vec3 beside = facing.at(at, (BarMesh.WIDTH / 2 + 0.05) * scale, 0);
            double block = facing.focal / facing.depth(beside);
            int pixels = Math.max(1, (int) Math.round(text / 16 * block));
            letters(out, facing.at(beside, 0, 3.5 * pixels / block), bar.text(), withAlpha(bar.argb() | 0xFF000000, alpha),
                    pixels, true, facing);
        });
    }

    /** The game draws opaque quads before the sky, which then covers them. One step less than opaque goes after it. */
    static int afterSky(int argb) {
        return argb >>> 24 == 0xFF ? argb & 0xFFFFFF | 0xFE000000 : argb;
    }

    /**
     * Text whose top left corner is there, each letter pixel a whole number of screen pixels.
     * The outline is the same text one letter pixel out on all eight sides, so the ends of strokes and dots are
     * closed too: it reads over sky, snow and its own beam. It lies a
     * little further along the line of sight, so it stays exactly behind the letters.
     */
    private static void letters(GizmoPrimitives out, Vec3 at, String text, int color, int pixels, boolean outline, Facing facing) {
        Vec3 corner = facing.onPixel(at);
        double pixel = pixels * facing.depth(corner) / facing.focal;
        boolean ours = WorldFont.on();
        String line = ours ? WorldFont.mark(text, pixels) : text;
        if (outline) {
            // Our letters have thinner strokes than the game's blocks: a full letter pixel around them would fill them up.
            double rim = ours ? Math.max(1, Math.round(pixels * .6)) / (double) pixels : 1;
            double far = 1.0005;
            var dark = new TextGizmo.Style(withAlpha(color & 0xFF000000 | RIM, .85f), (float) (pixel * far * 16), OptionalDouble.of(0));
            Vec3 behind = facing.camera.add(corner.subtract(facing.camera).scale(far));
            for (int x = -1; x <= 1; x++) {
                for (int y = -1; y <= 1; y++) {
                    if (x != 0 || y != 0) out.addText(facing.at(behind, pixel * far * rim * x, pixel * far * rim * y), line, dark);
                }
            }
        }
        out.addText(corner, line, new TextGizmo.Style(color, (float) (pixel * 16), OptionalDouble.of(0)));
    }

    /** Three quarters to white: a hint of the mark's colour, while blue letters stay readable on the sky. */
    private static int lighter(int argb) {
        return argb & 0xFF000000 | 0xC0C0C0 + (argb >> 2 & 0x3F3F3F);
    }

    /** Letters are this high; near ones hang a little below their place, far ones grow upwards from there. */
    private static final int LETTER_HEIGHT = 8;
    private static final double LABEL_FOOT = .16;

    /** Far letters are blocks high: they stand over their place and do not hang down across the mark. */
    private static double lift(double pixel) {
        return Math.max(0, LETTER_HEIGHT * pixel - LABEL_FOOT);
    }

    private static void label(String text, Vec3 at, int color, MarkerLook look, boolean outline, boolean throughWalls, Facing facing) {
        double depth = facing.depth(at);
        int pixels = MarkerMath.labelPixels(look, at.distanceTo(facing.camera), facing.focal, facing.height);
        double pixel = pixels * depth / facing.focal;
        double half = WorldFont.width(text, pixels) / 2.0;
        if (facing.covered(facing.at(at, 0, lift(pixel) - LETTER_HEIGHT / 2.0 * pixel), (2 * half + 2) * pixel, (LETTER_HEIGHT + 2) * pixel)) return;
        Vec3 there = facing.at(at, -half * pixel, lift(pixel));
        Vec3 corner = throughWalls ? facing.beforeFog(there) : there;
        int argb = afterSky(outline ? lighter(color) : color);
        onTop(Gizmos.addGizmo((out, alpha) -> letters(out, corner, text, withAlpha(argb, alpha), pixels, outline, facing)), throughWalls);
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
            case Shape.Line step -> {
                var l = GuideDots.dash(step);
                onTop(Gizmos.line(vec(l.from()), vec(l.to()), afterSky(l.argb()), leadWidth(step.ground())), l.throughWalls());
            }
            case Shape.Beam b -> beam(b, b.argb(), 1, Math.max(BEAM_TOP, b.base().y() + 1), facing);
            case Shape.Label t -> {
                Vec3 at = vec(t.position());
                double distance = at.distanceTo(camera);
                label(MarkerMath.labelText(t.text(), t.showDistance(), distance), at, t.argb(), MarkerLook.KEEP,
                        MarkerLook.KEEP.labelShadow(), t.throughWalls(), facing);
            }
            case Shape.Tag t -> tag(t, camera, facing);
            case Shape.Round r -> round(r, r.argb(), LINE_WIDTH);
            case Shape.Arc a -> arc(a, a.argb(), LINE_WIDTH);
            case Shape.Lead l -> lead(l, l.argb(), LINE_WIDTH);
            case Shape.Bar b -> bar(b, camera, facing);
            case Shape.Guide g -> lead(g, g.argb(), leadWidth(g.ground()), g.throughWalls(), camera, facing);
            case Shape.Quad q -> quad(q, q.argb());
            case Shape.Ghost g -> ghost(g);
            case Shape.Icon i -> draw(text(i), camera, facing);
            case Shape.GhostHead h -> ghostHead(h);
        }
    }

    /** Dots up to the way where the ground is known, else a line from the player's body. */
    private void lead(Shape.Guide guide, int color, float width, boolean throughWalls, Vec3 camera, Facing facing) {
        if (!dotted(guide)) {
            guide(guide, color, width, throughWalls);
            return;
        }
        var feet = feet();
        if (feet == null) return;
        if (pickup) dots.offerLead(guide, feet, color, throughWalls);
        else onTop(dots.lead(guide, feet, color, camera, facing.right, facing.up, facing.near), throughWalls);
    }

    /**
     * A soft column of light that always shows its flat side: strongest at the foot, paler in the middle, no edges.
     * It is drawn over blocks: it is for finding a place from afar, and in the 2026-12-17 playtest a building in front
     * hid the whole column, so no beam showed at all.
     */
    private static void beam(Shape.Beam beam, int color, float wide, double top, Facing facing) {
        Vec3 base = vec(beam.base());
        double x = base.x - facing.camera.x, z = base.z - facing.camera.z;
        double far = Math.hypot(x, z);
        double half = Math.max(BEAM_HALF_WIDTH * wide, BEAM_LEAST * Math.max(far, 1) / facing.focal);
        // Across the line of sight. Right under or over it there is none, so it is the camera's own right.
        double rx = far < .5 ? facing.right.x : -z / far, rz = far < .5 ? facing.right.z : x / far;
        double nx = far < .01 ? 0 : -x * .002, nz = far < .01 ? 0 : -z * .002;
        int pale = lighter(color);
        onTop(Gizmos.addGizmo((out, alpha) -> {
            double low = base.y;
            for (int i = 0; i <= BEAM_STEPS && low < top; i++) {
                double high = i == BEAM_STEPS ? top : Math.min(top, base.y + BEAM_FADES * (i + 1) / BEAM_STEPS);
                float share = alpha * (1 - .5f * Math.min(1, (i + .5f) / BEAM_STEPS));
                strip(out, base.x, base.z, rx * half, rz * half, low, high, withAlpha(color, BEAM_ALPHA * share));
                // The middle lies a little nearer to the eyes, so it is always the one in front.
                strip(out, base.x + nx, base.z + nz, rx * half * BEAM_CORE, rz * half * BEAM_CORE, low, high,
                        withAlpha(pale, BEAM_CORE_ALPHA * share));
                low = high;
            }
        }), true);
    }

    private static void strip(GizmoPrimitives out, double x, double z, double dx, double dz, double low, double high, int argb) {
        out.addQuad(new Vec3(x - dx, high, z - dz), new Vec3(x - dx, low, z - dz), new Vec3(x + dx, low, z + dz),
                new Vec3(x + dx, high, z + dz), argb);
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
                int color = withAlpha(b.argb(), alpha);
                if ((color >>> 24) == 0) return;
                beam(b, color, MarkerMath.width(look, 1), MarkerMath.beamTop(look, base.y()), facing);
            }
            case Shape.Label t -> {
                Vec3 at = vec(t.position());
                double d = at.distanceTo(camera);
                if (!MarkerMath.shown(look, d) || !MarkerMath.labelShown(look, d)) return;
                int argb = target == null ? t.argb() : theme.get().color(target.text());
                int color = withAlpha(argb, MarkerMath.labelAlpha(look, d));
                if ((color >>> 24) == 0) return;
                label(MarkerMath.labelText(t.text(), MarkerMath.distanceText(look, t.showDistance()), d), at, color,
                        look, look.labelShadow(),
                        target == null && MarkerMath.throughWalls(look, t.throughWalls()), facing);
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
                if ((color >>> 24) != 0) lead(g, color, MarkerMath.width(look, leadWidth(g.ground())),
                        MarkerMath.throughWalls(look, g.throughWalls()), camera, facing);
            }
            case Shape.Line step -> {
                int color = withAlpha(step.argb(), MarkerMath.alpha(look, 0, false));
                if ((color >>> 24) == 0) return;
                var l = GuideDots.dash(step);
                onTop(Gizmos.line(vec(l.from()), vec(l.to()), afterSky(color), MarkerMath.width(look, leadWidth(step.ground()))),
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
