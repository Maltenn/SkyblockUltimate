package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;

/**
 * What a player could stand on or walk through inside one box of the loaded world, for working out a way on foot.
 * It knows no block by name. Only ever show the way to a place that is known already: never list, count or draw
 * what lies in the box. Client thread only.
 */
@Experimental
public interface GroundBlocks {
    /** Nothing in the way, or a door that opens by hand. */
    int FREE = 0;
    int WATER = -1;
    int LADDER = -2;
    int LAVA = -3;
    /** Not read, not loaded or outside the box. */
    int UNKNOWN = -4;
    /** Longest side of a box. */
    int SIDE = 160;
    /** Most blocks in a box. */
    int BLOCKS = 700_000;

    default boolean available() { return false; }

    /**
     * Reads the blocks min to max (inclusive integer corners), a little every tick, and keeps up with changes until
     * closed. Never ready without a source or for a box beyond {@link #SIDE} or {@link #BLOCKS}.
     */
    default Ground read(Vec3 min, Vec3 max) { return Ground.NONE; }

    /** One box that is being read. */
    @Experimental
    interface Ground extends Subscription {
        Ground NONE = new Ground() {
            @Override public boolean ready() { return false; }
            @Override public int version() { return 0; }
            @Override public int at(int x, int y, int z) { return UNKNOWN; }
            @Override public void close() {}
        };

        /** Whether every loaded part was read once. */
        boolean ready();

        /** Another number after something in the box changed. */
        int version();

        /** How high the block fills its space in sixteenths, 1 to 24, or one of the constants above. */
        int at(int x, int y, int z);
    }
}
