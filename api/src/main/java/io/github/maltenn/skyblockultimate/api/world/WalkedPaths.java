package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Ways along ground the player has walked, learned per island from the player's own steps, and along mapped
 * ground that comes with the mod where the player has not been yet. Nothing is guessed: where no way is known,
 * {@link Route#NONE} says so and the caller draws what it drew before. Client thread only.
 */
@Experimental
public interface WalkedPaths {
    /** Learns while open. Without a learner every trail answers {@link Route#NONE}. */
    Subscription learn(Id owner);

    /**
     * Also leads over the mapped ground that comes with the mod while this is open and {@link #learn} is too. It is
     * never saved, counted in {@link #known} or forgotten.
     */
    Subscription mapped(Id owner);

    /**
     * Also finds ways over the ground itself while this is open and {@link #learn} is too: the game's loaded chunks are
     * read once per visit, and only where a player can stand is kept. A {@link Trail} then answers with the known way
     * at once and with the best one a moment later. Only trails that are asked again do so.
     */
    default Subscription surveyed(Id owner) {
        throw new UnsupportedOperationException("These paths cannot read the ground");
    }

    /** What is known of the ground here, and what it was good for since the game started. */
    default Survey survey() {
        return Survey.NONE;
    }

    /** One destination followed over time. Keep it in a field; it needs no closing. */
    Trail trail();

    /** An order to visit several places in. Keep it in a field; it needs no closing. */
    Round round();

    /** How far it is to walk to several places, to choose between them. Keep it in a field; it needs no closing. */
    default Walks walks() {
        throw new UnsupportedOperationException("These paths cannot compare places");
    }

    /**
     * Dangers one feature tells every guide about: each trail keeps out of them as with {@link Trail#avoid}, beside its own
     * places. Close it, or set an empty list, when they are gone. This does not make any way safe.
     */
    default Dangers dangers(Id owner) {
        throw new UnsupportedOperationException("These paths cannot avoid places");
    }

    /** Whether ways are kept on this island. Private and changing places are left out. */
    boolean here();

    /**
     * The mapped ground of this island that is walked along, without drops, ladders and pads: for a map, not for a way.
     * Empty while it is still being read and without {@link #mapped}. The same list comes back until that changes.
     */
    default List<Stretch> mappedGround() {
        return List.of();
    }

    /** Blocks of path known on this island, each stretch counted once. */
    long known();

    /** Forgets this island, on disk too. False when nothing was known. */
    boolean forget();

    /**
     * @param chunks of this island whose ground is known
     * @param ways found over the ground where a known way led there too
     * @param known blocks of those known ways together
     * @param best blocks of the ways over the ground instead of them
     */
    @Experimental
    record Survey(int chunks, int ways, long known, long best) {
        public static final Survey NONE = new Survey(0, 0, 0, 0);
    }

    /** A straight piece of ground, both ends at foot height. */
    @Experimental
    record Stretch(Vec3 from, Vec3 to) {}

    /** Cheap to ask every tick: the same object comes back until the way changes. */
    @Experimental
    interface Trail {
        /**
         * Keeps this trail alone out of these places from now on, on every kind of ground; an empty list ends it. No step
         * of a way passes through one, nor does the stretch from the player to it or from its end to the target: where
         * that is not possible there is no way. A player inside one is led out, not nearer to its middle and never back
         * in. The same places again cost nothing. This does not make a way safe: it knows only the places it is given.
         */
        default void avoid(List<Avoided> places) {
            throw new UnsupportedOperationException("This trail cannot avoid places");
        }

        Route to(Vec3 feet, Vec3 target);

        /** To a column of blocks, at any height. */
        Route to(Vec3 feet, double x, double z);
    }

    /** The dangers of one feature. */
    @Experimental
    interface Dangers extends Subscription {
        /** Replaces the last places. The same ones again cost nothing; other ones make every trail look for a way again. */
        void set(List<Avoided> places);
    }

    /** A round place to keep out of, with its middle at foot height. */
    @Experimental
    record Avoided(Vec3 middle, double radius) {
        public Avoided {
            Objects.requireNonNull(middle, "middle");
            if (!(radius > 0)) throw new IllegalArgumentException("A place needs a size");
        }
    }

    /**
     * Blocks to walk from the player to each of a few places. The known ways answer at once and the ground itself a
     * moment later, by one search for all of them: ask again at least every 10 ticks, also while the player stands still.
     */
    @Experimental
    interface Walks {
        /**
         * One number for every place, infinite where no known way ends within 12 blocks of it. A pad counts as 10. It is up to a few steps old. The same list comes
         * back until something changes.
         */
        List<Double> from(Vec3 feet, List<Vec3> places);
    }

    /**
     * A good order over known ground, not a proven shortest one. It is worked out in the background, once for each
     * {@link #over} and again when the ways themselves change: following it costs nothing.
     */
    @Experimental
    interface Round {
        /**
         * Asks for an order over these places instead of the last ones.
         *
         * @param before the order followed until now, as numbers of {@code places}, or empty. Its first place stays
         *     first unless another beginning saves a good stretch
         */
        void over(List<Vec3> places, List<Integer> before);

        /**
         * The order from where the player was when it was worked out, as numbers of the places. Ask now and then
         * until it is there: the same object comes back until there is a new one.
         *
         * @return null while it is worked on. Places no known way leads to are left out, so it is empty where no way
         *     is known. The ground around the player counts as known too, with {@link WalkedPaths#surveyed}. Where the player cannot get back from a place, that place comes after those they can
         */
        List<Integer> from(Vec3 feet);
    }

    /** What a step of a way is made of. */
    @Experimental
    enum Ground {
        /** The player walked it, or the game showed its blocks. */
        WALKED,
        /** It comes with the mod: not walked by this player, and the map may have changed since. */
        MAPPED,
        /** From a launch or teleport pad to where it puts the player. */
        LEAP
    }

    /**
     * The known way that is left, nearest point first, at foot height.
     *
     * @param points empty when no known way helps
     * @param joined whether the player stands on the way; otherwise the stretch to the first point is unknown
     * @param target where it leads; the stretch from the last point to it is unknown. Null for {@link #NONE}
     * @param ground for every point, what the step to it is made of; the first is the one the player is on
     */
    @Experimental
    record Route(List<Vec3> points, boolean joined, Vec3 target, List<Ground> ground) {
        public static final Route NONE = new Route(List.of(), false, null);
        private static final int DRAWN = 48;
        /** How far the line runs above the ground. */
        public static final double LIFT = 0.6;

        public Route {
            points = List.copyOf(points);
            ground = List.copyOf(ground);
            if (!points.isEmpty()) Objects.requireNonNull(target, "target");
            if (points.size() != ground.size()) throw new IllegalArgumentException("One ground for every point");
        }

        /** A way over walked ground only. */
        public Route(List<Vec3> points, boolean joined, Vec3 target) {
            this(points, joined, target, Collections.nCopies(points.size(), Ground.WALKED));
        }

        public boolean isEmpty() {
            return points.isEmpty();
        }

        /** Where the line begins. */
        public Vec3 first() {
            return points.getFirst().add(0, LIFT, 0);
        }

        /** Whether the stretch from the player to {@link #first} is known ground. */
        public boolean firm() {
            return joined && !ground.isEmpty() && ground.getFirst() != Ground.LEAP;
        }

        /** The same colour, faint, for a stretch nobody knows. */
        public static int faint(int argb) {
            return (argb >>> 24) / 3 << 24 | argb & 0xffffff;
        }

        /** From the player to {@link #first}, faint where that stretch is unknown. */
        public Shape.Guide lead(int argb, boolean throughWalls) {
            return new Shape.Guide(first(), false, firm() ? argb : faint(argb), throughWalls, firm() ? ground.getFirst() : Ground.LEAP);
        }

        /**
         * Steps along the next stretch, always hidden by blocks in front, then a faint straight line to the target.
         * Each step says what it is made of, so that walked and mapped ground look different; a leap is faint.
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
                Ground step = ground.get(i);
                lines.add(new Shape.Line(from, to, step == Ground.LEAP ? faint(argb) : argb, false, step));
                from = to;
            }
            if (shown == points.size()) lines.add(new Shape.Line(from, target, faint(argb), throughWalls, Ground.LEAP));
            return List.copyOf(lines);
        }
    }
}
