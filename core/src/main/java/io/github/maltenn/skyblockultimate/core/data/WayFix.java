package io.github.maltenn.skyblockultimate.core.data;

import io.github.maltenn.skyblockultimate.api.Id;
import java.util.List;

/**
 * A correction to the ways of one island that come with the mod, after Hypixel changed the map.
 *
 * @param closed steps through one of these boxes are gone
 * @param added new ways. A box never closes one of these, only what is in the file
 */
public record WayFix(Id id, String island, VersionRange versions, List<Box> closed, List<Line> added) {
    /** Blocks, both corners included. The height counts where the feet are. */
    public record Box(int x1, int y1, int z1, int x2, int y2, int z2) {
        public Box {
            if (x1 > x2 || y1 > y2 || z1 > z2) throw new IllegalArgumentException("a box goes from its low to its high corner");
        }

        /** Whether a straight line between two places at foot height passes through. */
        public boolean cuts(double ax, double ay, double az, double bx, double by, double bz) {
            double[] range = {0, 1};
            return clip(range, ax, bx, x1, x2 + 1) && clip(range, ay, by, y1, y2 + 1) && clip(range, az, bz, z1, z2 + 1);
        }

        private static boolean clip(double[] range, double a, double b, double low, double high) {
            if (a == b) return a >= low && a <= high;
            double t1 = (low - a) / (b - a), t2 = (high - a) / (b - a);
            range[0] = Math.max(range[0], Math.min(t1, t2));
            range[1] = Math.min(range[1], Math.max(t1, t2));
            return range[0] <= range[1];
        }
    }

    public enum Kind {
        WALK,
        /** Only in the order given, such as a drop. */
        ONE_WAY,
        /** From a pad to where it puts the player. */
        LEAP
    }

    /** @param points blocks at foot height: x, y, z of one after the other */
    public record Line(Kind kind, List<List<Integer>> points) {
        /** Blocks between two points of a way on foot. Longer ones would not show a wall or a bend. */
        public static final int LONGEST = 64;

        public Line {
            points = points.stream().map(List::copyOf).toList();
            if (points.size() < 2) throw new IllegalArgumentException("a way needs two points");
            for (int i = 1; i < points.size() && kind != Kind.LEAP; i++) {
                var a = points.get(i - 1);
                var b = points.get(i);
                double dx = a.get(0) - b.get(0), dz = a.get(2) - b.get(2);
                if (dx * dx + dz * dz > LONGEST * LONGEST) throw new IllegalArgumentException("more than 64 blocks between two points");
            }
        }
    }

    public WayFix {
        closed = List.copyOf(closed);
        added = List.copyOf(added);
        if (closed.isEmpty() && added.isEmpty()) throw new IllegalArgumentException(id + ": changes nothing");
    }
}
