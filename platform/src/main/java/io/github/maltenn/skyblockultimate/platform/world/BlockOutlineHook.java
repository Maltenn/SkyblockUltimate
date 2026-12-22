package io.github.maltenn.skyblockultimate.platform.world;

import io.github.maltenn.skyblockultimate.api.render.BlockOutlines.Look;
import io.github.maltenn.skyblockultimate.core.render.BlockOutlineRegistry;
import io.github.maltenn.skyblockultimate.core.render.OutlineGlide;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.gizmos.CuboidGizmo;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Fabric calls us after vanilla's null check, inside submitBlockOutline. */
public final class BlockOutlineHook {
    private final BlockOutlineRegistry registry;
    private final BooleanSupplier reducedMotion;
    private boolean failed;
    private boolean seen;
    private Look look;
    private OutlineGlide glide;
    private VoxelShape shape;
    private DrawableGizmoPrimitives mesh;
    private double lastX, lastY, lastZ;

    // Client game test observes the decision at the cancellable vanilla call.
    private static volatile long custom, vanilla, empty;

    public static long custom() { return custom; }
    public static long vanilla() { return vanilla; }
    public static long empty() { return empty; }

    private BlockOutlineHook(BlockOutlineRegistry registry, BooleanSupplier reducedMotion) {
        this.registry = registry;
        this.reducedMotion = reducedMotion;
    }

    public static void install(BlockOutlineRegistry registry, BooleanSupplier reducedMotion) {
        var hook = new BlockOutlineHook(registry, reducedMotion);
        try {
            LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
                if (context.levelState().blockOutlineRenderState == null) {
                    hook.reset();
                    empty++;
                }
            });
            LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register(hook::before);
        } catch (RuntimeException | LinkageError unavailable) {
            hook.failed = true;
        }
    }

    private void reset() {
        glide = null;
        mesh = null;
        shape = null;
        look = null;
    }

    private boolean before(LevelSubmitContext context, BlockOutlineRenderState target) {
        if (!failed) {
            try {
                if (!seen) {
                    seen = true;
                    Minecraft.getInstance().execute(() -> registry.report(true));
                }
                Look next = registry.current();
                if (next != null && (next.strength() != 0 || next.fillStrength() != 0)
                        && !target.shape().isEmpty()) {
                    draw(context, target, next);
                    custom++;
                    return false;
                }
            } catch (RuntimeException | LinkageError unavailable) {
                failed = true;
                Minecraft.getInstance().execute(() -> registry.report(false));
            }
        }
        reset();
        vanilla++;
        return true;
    }

    private void draw(LevelSubmitContext context, BlockOutlineRenderState target, Look next) {
        var pos = target.pos();
        long now = System.nanoTime() / 1_000_000;
        boolean smooth = next.smooth() && !reducedMotion.getAsBoolean();
        if (look != next) reset();
        if (glide == null || glide.x() != pos.getX() || glide.y() != pos.getY() || glide.z() != pos.getZ()) {
            glide = OutlineGlide.target(glide, pos.getX(), pos.getY(), pos.getZ(), now, smooth);
        }
        double x = smooth ? glide.xAt(now) : glide.x();
        double y = smooth ? glide.yAt(now) : glide.y();
        double z = smooth ? glide.zAt(now) : glide.z();
        if (mesh == null || shape != target.shape() || x != lastX || y != lastY || z != lastZ) {
            mesh = new DrawableGizmoPrimitives();
            build(mesh, target.shape(), next, x, y, z);
            shape = target.shape();
            look = next;
            lastX = x;
            lastY = y;
            lastZ = z;
        }
        // Same depth-tested primitives as standard world gizmos, submitted in this pass.
        mesh.submit(context.submitNodeCollector(), context.levelState().cameraRenderState, false);
    }

    static void build(DrawableGizmoPrimitives out, VoxelShape shape, Look look, double x, double y, double z) {
        if (look.strength() > 0) {
            int line = argb(look.outline(), look.strength());
            // Actual edges avoid drawing seams across stairs and other composite shapes.
            shape.forAllEdges((a, b, c, d, e, f) -> out.addLine(
                    new Vec3(x + a, y + b, z + c), new Vec3(x + d, y + e, z + f), line, (float) look.width()));
        }
        if (look.fillStrength() > 0) {
            var style = GizmoStyle.fill(argb(look.fill(), look.fillStrength()));
            shape.forAllBoxes((a, b, c, d, e, f) -> new CuboidGizmo(
                    new AABB(x + a, y + b, z + c, x + d, y + e, z + f).inflate(.001),
                    style, false).emit(out, 1));
        }
    }

    private static int argb(int rgb, int percent) {
        return rgb | ((255 * percent + 50) / 100 << 24);
    }
}
