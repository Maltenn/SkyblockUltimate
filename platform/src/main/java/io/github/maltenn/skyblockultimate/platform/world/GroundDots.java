package io.github.maltenn.skyblockultimate.platform.world;

import static io.github.maltenn.skyblockultimate.core.world.MarkerMath.withAlpha;

import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.core.world.GuideDots;
import io.github.maltenn.skyblockultimate.core.world.GuidePellets;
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
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Guide lines as flat squares on the ground, or as small dots in the air to pick up: solid ones where the player walked, hollow ones on ready-made ways. Where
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
    /** Ground this far above the player's feet: from where dots tilt up, and where they stand upright. */
    private static final double TILTS = .6, UPRIGHT = 1.8, EYES = 1.62;
    /** The middle of a dot above foot height on a climb, and of one to pick up above the ground. */
    private static final double CLIMBING = .5, HANGS = .4;
    /** A pixel of a dot to pick up, and where one flies to, below the eyes. */
    private static final double PIXEL = .055, INTO = .5;
    /** Ground beside a dot counts for it up to this much higher. */
    private static final double UNEVEN = .5;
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
    private final GuidePellets pellets = new GuidePellets();
    private final BlockPos.MutableBlockPos spot = new BlockPos.MutableBlockPos();

    /** How many times their normal size the dots are ({@code appearance.size.guide_line}). */
    private static double times = 1;

    static void size(double value) {
        times = value;
    }

    /** Forgets the ways nobody asked for in this frame. */
    void frame() {
        for (int i = known.size() - 1; i >= 0; i--) {
            if (!known.get(i).used) known.remove(i);
            else known.get(i).used = false;
        }
    }

    /** Draws the steps from {@code from} up to {@code to}; {@code last} when the way ends there. */
    GizmoProperties draw(List<Shape> shapes, int from, int to, boolean last, int color, Vec3 camera, Vec3 right, Vec3 up, Vec3 near) {
        return draw(of(shapes, from, to, last), color, camera, right, up, near);
    }

    /** From the player to where the way begins. */
    GizmoProperties lead(Shape.Guide guide, io.github.maltenn.skyblockultimate.api.world.Vec3 feet, int color, Vec3 camera, Vec3 right, Vec3 up, Vec3 near) {
        lead.lead(feet, guide.to(), WalkedPaths.Route.LIFT, guide.ground() == WalkedPaths.Ground.MAPPED, this::top);
        return draw(lead, color, camera, right, up, near);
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

    /** The other look: the same places as dots in the air, which the player picks up. */
    void offer(List<Shape> shapes, int from, int to, boolean last, int color, boolean throughWalls) {
        pellets.offer(of(shapes, from, to, last), color, throughWalls);
    }

    /** The piece from the player to those. */
    void offerLead(Shape.Guide guide, io.github.maltenn.skyblockultimate.api.world.Vec3 feet, int color, boolean throughWalls) {
        lead.lead(feet, guide.to(), WalkedPaths.Route.LIFT, guide.ground() == WalkedPaths.Ground.MAPPED, this::top);
        pellets.lead(lead, guide.to(), color, throughWalls);
    }

    /** Draws what is left to pick up. Returns how many dots the player picked up in this frame. */
    int pellets(io.github.maltenn.skyblockultimate.api.world.Vec3 feet, boolean still, Vec3 camera, Vec3 right, Vec3 up, Vec3 near) {
        if (pellets.idle()) return 0;
        double ms = System.nanoTime() / 1e6;
        int picked = pellets.finish(feet, ms);
        pellets(false, ms, still, camera, right, up, near);
        pellets(true, ms, still, camera, right, up, near);
        return picked;
    }

    /** For another world, another look, or no SkyBlock. */
    void noPellets() {
        pellets.clear();
    }

    /** For the test. */
    GuidePellets pellets() {
        return pellets;
    }

    private void pellets(boolean throughWalls, double ms, boolean still, Vec3 camera, Vec3 right, Vec3 up, Vec3 near) {
        boolean any = false;
        for (int i = 0; i < pellets.pellets().size() && !any; i++) any = pellets.pellets().get(i).throughWalls() == throughWalls;
        for (int i = 0; i < pellets.flying().size() && !any && !still; i++) any = pellets.flying().get(i).throughWalls() == throughWalls;
        if (!any) return;
        var gizmo = Gizmos.addGizmo((out, alpha) -> {
            for (var p : pellets.pellets()) {
                if (p.throughWalls() != throughWalls) continue;
                double grown = still ? 1 : p.grown(ms);
                pellet(out, p, p.x(), p.y() + hang(p), p.z(), .4 + .6 * grown, alpha * (float) (Math.max(.8, p.strength()) * grown),
                        camera, right, up, near);
            }
            if (still) return;
            for (var p : pellets.flying()) {
                if (p.throughWalls() != throughWalls) continue;
                // Slow at first, then quickly into the player, as items do.
                double t = p.flown(ms), on = t * t;
                double y = p.y() + hang(p);
                pellet(out, p, p.x() + (camera.x - p.x()) * on, y + (camera.y - INTO - y) * on, p.z() + (camera.z - p.z()) * on,
                        1 - .5 * on, alpha * (float) (1 - on), camera, right, up, near);
            }
        });
        if (throughWalls) gizmo.setAlwaysOnTop();
    }

    private static double hang(GuidePellets.Pellet p) {
        return p.climb() ? CLIMBING : HANGS;
    }

    /** A small round dot of game pixels that faces the player: a dark rim, the colour, and a light corner. */
    private static void pellet(GizmoPrimitives out, GuidePellets.Pellet p, double x, double y, double z, double share, float strength,
            Vec3 camera, Vec3 right, Vec3 up, Vec3 near) {
        double dx = x - camera.x, dy = y - camera.y, dz = z - camera.z;
        if (dx * near.x + dy * near.y + dz * near.z > -.1) return;
        double away = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double e = PIXEL * times * share * Math.clamp(away / GROWS, 1, LARGEST);
        var plane = new Plane(x, y, z, right, up.scale(-1));
        int full = WorldShapeRenderer.afterSky(withAlpha(p.argb(), strength));
        if (p.hollow()) {
            plane.flat(out, -e, -e, e, e, withAlpha(p.argb(), .3f * strength));
            plane.flat(out, -2 * e, -e, -e, e, full);
            plane.flat(out, e, -e, 2 * e, e, full);
        } else {
            plane.flat(out, -2 * e, -e, 2 * e, e, full);
        }
        plane.flat(out, -e, -2 * e, e, -e, full);
        plane.flat(out, -e, e, e, 2 * e, full);
        if (away >= RIMMED) return;
        int rim = withAlpha(RIM, (p.argb() >>> 24) / 255f * strength);
        plane.flat(out, -e, -3 * e, e, -2 * e, rim);
        plane.flat(out, -e, 2 * e, e, 3 * e, rim);
        plane.flat(out, -3 * e, -e, -2 * e, e, rim);
        plane.flat(out, 2 * e, -e, 3 * e, e, rim);
        plane.flat(out, -2 * e, -2 * e, -e, -e, rim);
        plane.flat(out, e, -2 * e, 2 * e, -e, rim);
        plane.flat(out, -2 * e, e, -e, 2 * e, rim);
        plane.flat(out, e, e, 2 * e, 2 * e, rim);
        if (p.hollow()) return;
        // A hair nearer to the eyes, so that it is always the one in front.
        new Plane(x + near.x * .004, y + near.y * .004, z + near.z * .004, right, up.scale(-1))
                .flat(out, -e, -e, 0, 0, withAlpha(0xFFFFFFFF, .55f * strength * (p.argb() >>> 24) / 255f));
    }

    private static GizmoProperties draw(GuideDots dots, int color, Vec3 camera, Vec3 right, Vec3 up, Vec3 near) {
        return Gizmos.addGizmo((out, alpha) -> {
            for (int i = 0; i < dots.count(); i++) {
                boolean climb = dots.climb(i);
                double x = dots.x(i), y = dots.y(i) + (climb ? CLIMBING : ABOVE), z = dots.z(i);
                double dx = x - camera.x, dy = y - camera.y, dz = z - camera.z;
                // Behind the eyes: this one can never be on the screen.
                if (dx * near.x + dy * near.y + dz * near.z > 1) continue;
                double away = Math.sqrt(dx * dx + dy * dy + dz * dz);
                double size = times * Math.clamp(away / GROWS, 1, LARGEST);
                float strength = (float) dots.strength(i) * alpha;
                double half = (dots.hollow(i) ? HOLLOW : SOLID) * size;
                Plane plane = climb ? new Plane(x, y, z, right, up.scale(-1)) : lying(x, y, z, dx, dy, dz, half);
                if (dots.hollow(i)) {
                    double inner = half - EDGE_WIDE * size;
                    plane.flat(out, -inner, -inner, inner, inner, withAlpha(color, .22f * strength));
                    plane.frame(out, inner, half, withAlpha(color, .9f * strength));
                } else {
                    plane.flat(out, -half, -half, half, half, WorldShapeRenderer.afterSky(withAlpha(color, strength)));
                }
                if (away < RIMMED) plane.frame(out, half, half + RIM_WIDE * size, withAlpha(RIM, (color >>> 24) / 255f * strength));
            }
        });
    }

    /**
     * Flat on the ground, or, on ground above the player's feet, tilted up towards them: from below the edge of the block
     * would hide a flat one.
     */
    private static Plane lying(double x, double y, double z, double dx, double dy, double dz, double half) {
        // The side of the block the player is on, so that a dot lies in line with the blocks however they look at it.
        boolean alongX = Math.abs(dx) > Math.abs(dz);
        double ax = alongX ? Math.signum(dx) : 0, az = alongX ? 0 : dz < 0 ? -1 : 1;
        double t = Math.clamp((dy + EYES - TILTS) / (UPRIGHT - TILTS), 0, 1) * Math.PI / 2;
        double sin = Math.sin(t), cos = Math.cos(t);
        return new Plane(x, y + half * sin, z, new Vec3(az, 0, -ax), new Vec3(ax * cos, sin, az * cos));
    }

    /** A place to draw on: its middle, and two directions so that the side one sees is to the player. */
    private record Plane(double x, double y, double z, Vec3 u, Vec3 v) {
        private Vec3 at(double a, double b) {
            return new Vec3(x + u.x * a + v.x * b, y + u.y * a + v.y * b, z + u.z * a + v.z * b);
        }

        void flat(GizmoPrimitives out, double u0, double v0, double u1, double v1, int argb) {
            if (argb >>> 24 == 0) return;
            out.addQuad(at(u0, v0), at(u0, v1), at(u1, v1), at(u1, v0), argb);
        }

        /** Four strips around a square, side by side with it: nothing lies on top of anything else. */
        void frame(GizmoPrimitives out, double from, double to, int argb) {
            flat(out, -to, -to, to, -from, argb);
            flat(out, -to, from, to, to, argb);
            flat(out, -to, -from, -from, from, argb);
            flat(out, from, -from, to, from, argb);
        }
    }

    /** The highest ground under the dot, so that a layer of snow beside it does not cut it off. */
    private double top(double x, double y, double z) {
        double middle = one(x, y, z), best = middle;
        for (int i = 0; i < 4; i++) {
            double edge = one(x + ((i & 1) == 0 ? -SOLID : SOLID), y, z + ((i & 2) == 0 ? -SOLID : SOLID));
            if (edge > best && edge - middle <= UNEVEN) best = edge;
        }
        return best;
    }

    /** The top of what one stands on near that height, or the height itself where the server shows no blocks. */
    private double one(double x, double y, double z) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return y;
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        if (!RealChunks.has(level.getChunkSource(), bx >> 4, bz >> 4)) return y;
        double best = y, off = 1.3, lid = Double.POSITIVE_INFINITY;
        for (int by = (int) Math.floor(y) + 1; by >= (int) Math.floor(y) - 2; by--) {
            var state = level.getBlockState(spot.set(bx, by, bz));
            double cover = cover(state.getShape(level, spot));
            double top = by + Math.max(high(state.getCollisionShape(level, spot), x - bx, z - bz), cover);
            // Ground under a layer of snow is nearer to where one stands in it, but nobody sees a dot there.
            boolean buried = top >= lid;
            lid = cover > 0 ? by : Double.POSITIVE_INFINITY;
            if (!buried && Math.abs(top - y) < off) {
                off = Math.abs(top - y);
                best = top;
            }
        }
        return best;
    }

    private static double high(VoxelShape shape, double x, double z) {
        return shape.isEmpty() ? Double.NEGATIVE_INFINITY : shape.max(Direction.Axis.Y, z, x);
    }

    /** Snow, petals and moss are higher than what one stands on in them. Only what covers its whole block hides a dot; grass does not. */
    private static double cover(VoxelShape seen) {
        if (seen.isEmpty() || seen.min(Direction.Axis.Y) > 0 || seen.min(Direction.Axis.X) > .07 || seen.max(Direction.Axis.X) < .93
                || seen.min(Direction.Axis.Z) > .07 || seen.max(Direction.Axis.Z) < .93) return Double.NEGATIVE_INFINITY;
        return seen.max(Direction.Axis.Y);
    }
}
