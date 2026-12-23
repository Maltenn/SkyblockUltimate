package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Ways along ground the player has walked, learned per island from the player's own steps. Nothing is
 * shipped and nothing is guessed: where no way is known, {@link Route#NONE} says so and the caller draws
 * what it drew before. Client thread only.
 */
@Experimental
public interface WalkedPaths {
    /** Learns while open. Without a learner every trail answers {@link Route#NONE}. */
    Subscription learn(Id owner);

    /** One destination followed over time. Keep it in a field; it needs no closing. */
    Trail trail();

    /** Whether ways are kept on this island. Private and changing places are left out. */
    boolean here();

    /** Blocks of path known on this island, each stretch counted once. */
    long known();

    /** Forgets this island, on disk too. False when nothing was known. */
    boolean forget();

    /** Cheap to ask every tick: the same object comes back until the way changes. */
    @Experimental
    interface Trail {
        Route to(Vec3 feet, Vec3 target);

        /** To a column of blocks, at any height. */
        Route to(Vec3 feet, double x, double z);
    }

    /**
     * The walked way that is left, nearest point first, at foot height.
     *
     * @param points empty when no walked way helps
     * @param joined whether the player stands on the way; otherwise the stretch to the first point is unknown
     * @param target where it leads; the stretch from the last point to it is unknown. Null for {@link #NONE}
     */
    @Experimental
    record Route(List<Vec3> points, boolean joined, Vec3 target) {
        public static final Route NONE = new Route(List.of(), false, null);
        private static final int DRAWN = 48;
        private static final double LIFT = 0.6;

        public Route {
            points = List.copyOf(points);
            if (!points.isEmpty()) Objects.requireNonNull(target, "target");
        }

        public boolean isEmpty() {
            return points.isEmpty();
        }

        /** Where the line begins. */
        public Vec3 first() {
            return points.getFirst().add(0, LIFT, 0);
        }

        /** The same colour, faint, for a stretch nobody has walked yet. */
        public static int faint(int argb) {
            return (argb >>> 24) / 3 << 24 | argb & 0xffffff;
        }

        /**
         * Lines along the next stretch, always hidden by blocks in front, then a faint straight one to the target.
         *
         * @param throughWalls whether that last, unknown part shows through blocks
         */
        public List<Shape> lines(int argb, boolean throughWalls) {
            if (points.isEmpty()) return List.of();
            int shown = Math.min(points.size(), DRAWN);
            List<Shape> lines = new ArrayList<>(shown);
            Vec3 from = first();
            for (int i = 1; i < shown; i++) {
                Vec3 to = points.get(i).add(0, LIFT, 0);
                lines.add(new Shape.Line(from, to, argb, false));
                from = to;
            }
            if (shown == points.size()) lines.add(new Shape.Line(from, target, faint(argb), throughWalls));
            return List.copyOf(lines);
        }
    }
}
