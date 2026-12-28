package io.github.maltenn.skyblockultimate.platform.world;

import static io.github.maltenn.skyblockultimate.core.world.MarkerMath.withAlpha;

import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.core.world.GuideDots;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoPrimitives;
import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.Vec3;

/**
 * Guide lines as flat squares on the ground: solid ones where the player walked, hollow ones on ready-made ways. Where
 * they lie is worked out once for a way and looked at again every second, when more of the world may have loaded; a frame
 * only turns them into a few flat pieces, all in one gizmo.
 */
final class GroundDots {
    /** Half the edge of a dot, and what it lies above the ground so that the two do not flicker. */
    private static final double SOLID = .13, HOLLOW = .12, ABOVE = .06;
    /** Dots grow with distance from here on, so that the far end of a way can still be seen. */
    private static final double GROWS = 14, LARGEST = 2.4;
    /** Up to here a dot has its dark rim. Further away it would be thinner than a pixel. */
    private static final double RIMMED = 22;
    private static final double RIM_WIDE = .03, EDGE_WIDE = .045;
    private static final int RIM = 0xB207061A;
    private static final long AGAIN = 1_000_000_000L;

    /** One stretch of a way, by its first and last step. */
    private static final class Laid {
        final GuideDots dots = new GuideDots();
        Object first, last;
        int steps;
        long at;
        boolean used;
    }

    private final List<Laid> known = new ArrayList<>();
    private final GuideDots lead = new GuideDots();
    private final BlockPos.MutableBlockPos spot = new BlockPos.MutableBlockPos();

    /** Forgets the ways nobody asked for in this frame. */
    void frame() {
        for (int i = known.size() - 1; i >= 0; i--) {
            if (!known.get(i).used) known.remove(i);
            else known.get(i).used = false;
        }
    }

    /** Draws the steps from {@code from} up to {@code to}; {@code last} when the way ends there. */
    GizmoProperties draw(List<Shape> shapes, int from, int to, boolean last, int color, Vec3 camera, Vec3 near) {
        return draw(of(shapes, from, to, last), color, camera, near);
    }

    /** From the player to where the way begins. */
    GizmoProperties lead(Shape.Guide guide, io.github.maltenn.skyblockultimate.api.world.Vec3 feet, int color, Vec3 camera, Vec3 near) {
        lead.lead(feet, guide.to(), WalkedPaths.Route.LIFT, guide.ground() == WalkedPaths.Ground.MAPPED, this::top);
        return draw(lead, color, camera, near);
    }

    private GuideDots of(List<Shape> shapes, int from, int to, boolean last) {
        // Fading and safe colours make new shapes of a way, but keep its places.
        Object start = ((Shape.Line) shapes.get(from)).from(), end = ((Shape.Line) shapes.get(to - 1)).to();
        Laid found = null;
        for (int i = 0; i < known.size(); i++) {
            Laid each = known.get(i);
            if (each.first == start && each.last == end && each.steps == to - from) {
                found = each;
                break;
            }
        }
        long now = System.nanoTime();
        if (found == null) {
            found = new Laid();
            found.first = start;
            found.last = end;
            found.steps = to - from;
            found.at = now - AGAIN;
            known.add(found);
        }
        found.used = true;
        if (now - found.at >= AGAIN) {
            found.dots.lay(shapes, from, to, WalkedPaths.Route.LIFT, last, this::top);
            found.at = now;
        }
        return found.dots;
    }

    private static GizmoProperties draw(GuideDots dots, int color, Vec3 camera, Vec3 near) {
        return Gizmos.addGizmo((out, alpha) -> {
            for (int i = 0; i < dots.count(); i++) {
                double x = dots.x(i), y = dots.y(i) + ABOVE, z = dots.z(i);
                double dx = x - camera.x, dy = y - camera.y, dz = z - camera.z;
                // Behind the eyes: this one can never be on the screen.
                if (dx * near.x + dy * near.y + dz * near.z > 1) continue;
                double away = Math.sqrt(dx * dx + dy * dy + dz * dz);
                double size = Math.clamp(away / GROWS, 1, LARGEST);
                float strength = (float) dots.strength(i) * alpha;
                double half = (dots.hollow(i) ? HOLLOW : SOLID) * size;
                if (dots.hollow(i)) {
                    double inner = half - EDGE_WIDE * size;
                    square(out, x, y, z, inner, withAlpha(color, .22f * strength));
                    frame(out, x, y, z, inner, half, withAlpha(color, .9f * strength));
                } else {
                    square(out, x, y, z, half, WorldShapeRenderer.afterSky(withAlpha(color, strength)));
                }
                if (away < RIMMED) frame(out, x, y, z, half, half + RIM_WIDE * size, withAlpha(RIM, (color >>> 24) / 255f * strength));
            }
        });
    }

    private static void square(GizmoPrimitives out, double x, double y, double z, double half, int argb) {
        flat(out, x - half, z - half, x + half, z + half, y, argb);
    }

    /** Four strips around a square, side by side with it: nothing lies on top of anything else. */
    private static void frame(GizmoPrimitives out, double x, double y, double z, double from, double to, int argb) {
        flat(out, x - to, z - to, x + to, z - from, y, argb);
        flat(out, x - to, z + from, x + to, z + to, y, argb);
        flat(out, x - to, z - from, x - from, z + from, y, argb);
        flat(out, x + from, z - from, x + to, z + from, y, argb);
    }

    /** Seen from above. */
    private static void flat(GizmoPrimitives out, double x0, double z0, double x1, double z1, double y, int argb) {
        if (argb >>> 24 == 0) return;
        out.addQuad(new Vec3(x0, y, z0), new Vec3(x0, y, z1), new Vec3(x1, y, z1), new Vec3(x1, y, z0), argb);
    }

    /** The top of what one stands on near that height, or the height itself where the server shows no blocks. */
    private double top(double x, double y, double z) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return y;
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        if (!RealChunks.has(level.getChunkSource(), bx >> 4, bz >> 4)) return y;
        double best = y, off = 1.3;
        for (int by = (int) Math.floor(y) + 1; by >= (int) Math.floor(y) - 2; by--) {
            var shape = level.getBlockState(spot.set(bx, by, bz)).getCollisionShape(level, spot);
            if (shape.isEmpty()) continue;
            double top = by + shape.max(Direction.Axis.Y, z - bz, x - bx);
            if (Math.abs(top - y) < off) {
                off = Math.abs(top - y);
                best = top;
            }
        }
        return best;
    }
}
