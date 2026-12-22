package io.github.maltenn.skyblockultimate.platform.world;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.core.world.WorldShapeRegistry;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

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
    private static volatile long frames;
    private static volatile int failures;

    private final WorldShapeRegistry shapes;
    private final BooleanSupplier active;

    /** @param active true while shapes may be drawn (on SkyBlock) */
    public WorldShapeRenderer(WorldShapeRegistry shapes, BooleanSupplier active) {
        this.shapes = shapes;
        this.active = active;
    }

    public void register() {
        LevelRenderEvents.BEFORE_GIZMOS.register(this::draw);
    }

    private void draw(LevelSubmitContext context) {
        try {
            if (!drawAnywhere && !active.getAsBoolean()) {
                return;
            }
            List<Shape> all = shapes.shapes();
            if (all.isEmpty()) {
                return;
            }
            Vec3 camera = context.levelState().cameraRenderState.pos;
            for (Shape shape : all) {
                draw(shape, camera);
            }
            frames++;
        } catch (RuntimeException | LinkageError e) {
            // Drawing must never take the game down; three reports are enough to find the cause.
            if (failures++ < 3) {
                org.slf4j.LoggerFactory.getLogger("skyblockultimate").error("Could not draw world shapes", e);
            }
        }
    }

    /** Frames in which at least one shape was drawn, for the tests. */
    public static long frames() {
        return frames;
    }

    /** Frames whose drawing failed. */
    public static int failures() {
        return failures;
    }

    private static void draw(Shape shape, Vec3 camera) {
        switch (shape) {
            case Shape.Outline o -> {
                GizmoStyle style = o.filled()
                        ? GizmoStyle.strokeAndFill(o.argb(), LINE_WIDTH, withAlpha(o.argb(), 0.25f))
                        : GizmoStyle.stroke(o.argb(), LINE_WIDTH);
                onTop(Gizmos.cuboid(aabb(o.box()), style), o.throughWalls());
            }
            case Shape.Line l -> onTop(Gizmos.line(vec(l.from()), vec(l.to()), l.argb(), LINE_WIDTH), l.throughWalls());
            case Shape.Beam b -> {
                AABB column = new AABB(b.base().x() - BEAM_HALF_WIDTH, b.base().y(), b.base().z() - BEAM_HALF_WIDTH,
                        b.base().x() + BEAM_HALF_WIDTH, Math.max(BEAM_TOP, b.base().y() + 1), b.base().z() + BEAM_HALF_WIDTH);
                // Drawn over blocks: a beam is for finding a place from afar, and in the 2026-12-17
                // playtest a building in front hid the whole column, so no beam showed at all.
                onTop(Gizmos.cuboid(column, GizmoStyle.strokeAndFill(withAlpha(b.argb(), 0.8f), 1.5f,
                        withAlpha(b.argb(), 0.35f))), true);
            }
            case Shape.Label t -> {
                Vec3 at = vec(t.position());
                double distance = at.distanceTo(camera);
                String text = t.showDistance() ? t.text() + " (" + Math.round(distance) + "m)" : t.text();
                float scale = labelScale(distance);
                TextGizmo.Style style = TextGizmo.Style.forColorAndCentered(t.argb());
                onTop(Gizmos.billboardText(text, at, style.withScale(style.scale() * scale)), t.throughWalls());
            }
        }
    }

    /**
     * The same size on screen from 2 to 64 blocks: far labels stay readable and near ones do not fill the
     * screen (Marc's 2026-12-21 playtest, a Hideonleaf label up close).
     */
    static float labelScale(double distance) {
        return (float) Math.clamp(distance / 8, .25, 8);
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

    private static int withAlpha(int argb, float alpha) {
        int a = Math.round(((argb >>> 24) & 0xFF) * alpha);
        return (a << 24) | (argb & 0xFFFFFF);
    }
}
