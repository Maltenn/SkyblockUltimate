package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.ClickFaces;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** One bit per cell, eight consecutive bits per row. */
final class ClickCover {
    interface Sight {
        boolean hits(Vec3 inside, String face);
    }

    private record Face(int axis, int sign, String name) {
        Vec3 point(Vec3 corner, double u, double v, double lift) {
            double depth = (sign > 0 ? 1 : 0) + sign * lift;
            return switch (axis) {
                case 0 -> corner.add(depth, u, v);
                case 1 -> corner.add(u, depth, v);
                default -> corner.add(u, v, depth);
            };
        }

        Vec3 centre(Vec3 corner, int cell, double lift) {
            return point(corner, (cell % 8 + .5) / 8, (cell / 8 + .5) / 8, lift);
        }

        void rectangles(Vec3 corner, long cells, List<Box> patches) {
            while (cells != 0) {
                int first = Long.numberOfTrailingZeros(cells);
                int x = first % 8, y = first / 8;
                int width = Math.min(8 - x, Long.numberOfTrailingZeros(~(cells >>> first)));
                long row = ((1L << width) - 1) << first;
                int bottom = y;
                do {
                    cells &= ~row;
                    bottom++;
                    row <<= 8;
                } while (bottom < 8 && (cells & row) == row);
                patches.add(new Box(point(corner, x / 8., y / 8., .004),
                        point(corner, (x + width) / 8., bottom / 8., .004)));
            }
        }
    }

    private static final Face[] SIDES = {
        new Face(0, -1, "west"), new Face(0, 1, "east"),
        new Face(1, -1, "down"), new Face(1, 1, "up"),
        new Face(2, -1, "north"), new Face(2, 1, "south")
    };

    static Optional<ClickFaces> read(Vec3 eye, Vec3 corner, double reach, List<Box> bodies, Sight sight) {
        if (bodies.isEmpty()) return Optional.empty();
        long[] reachable = new long[6], covered = new long[6];
        boolean any = false;
        for (int i = 0; i < SIDES.length; i++) {
            Face face = SIDES[i];
            double offset = coord(eye, face.axis) - coord(corner, face.axis);
            if (face.sign > 0 ? offset <= 1 : offset >= 0) continue;
            for (int cell = 0; cell < 64; cell++) {
                Vec3 end = face.centre(corner, cell, 0);
                if (eye.distanceTo(end) > reach) continue;
                reachable[i] |= 1L << cell;
                for (Box body : bodies) {
                    if (crosses(eye, end, body)) {
                        covered[i] |= 1L << cell;
                        any = true;
                        break;
                    }
                }
            }
        }
        if (!any) return Optional.empty();

        int inView = 0, open = 0;
        List<Box> patches = new ArrayList<>();
        for (int i = 0; i < SIDES.length; i++) {
            Face face = SIDES[i];
            long visible = 0;
            for (long bits = reachable[i]; bits != 0; bits &= bits - 1) {
                int cell = Long.numberOfTrailingZeros(bits);
                if (sight.hits(face.centre(corner, cell, -.00001), face.name)) visible |= 1L << cell;
            }
            long free = visible & ~covered[i];
            inView += Long.bitCount(visible);
            open += Long.bitCount(free);
            face.rectangles(corner, free, patches);
        }
        return open == inView ? Optional.empty() : Optional.of(new ClickFaces(corner, inView, open, patches));
    }

    // Intersect the segment's parameter interval with each axis slab.
    private static boolean crosses(Vec3 eye, Vec3 end, Box box) {
        double enter = 0, exit = 1;
        for (int axis = 0; axis < 3; axis++) {
            double origin = coord(eye, axis), delta = coord(end, axis) - origin;
            double low = coord(box.min(), axis) - origin, high = coord(box.max(), axis) - origin;
            if (delta == 0) {
                if (low > 0 || high < 0) return false;
            } else {
                enter = Math.max(enter, (delta > 0 ? low : high) / delta);
                exit = Math.min(exit, (delta > 0 ? high : low) / delta);
                if (enter > exit) return false;
            }
        }
        return true;
    }

    private static double coord(Vec3 p, int axis) {
        return axis == 0 ? p.x() : axis == 1 ? p.y() : p.z();
    }
}
