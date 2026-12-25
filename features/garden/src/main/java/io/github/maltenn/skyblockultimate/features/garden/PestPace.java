package io.github.maltenn.skyblockultimate.features.garden;

import java.util.OptionalLong;

/**
 * How long pests really take. The time between two spawns counts only when the player farmed all along, and the cooldown
 * is measured from a spawn to the end the tab list then shows, so it includes the gear worn at that moment.
 */
final class PestPace {
    /** Killing the pests in between is part of farming, a longer break is not. */
    static final long BREAK = 120_000;
    /** The tab list raises the count once more for the rest of the same spawn. */
    private static final long SAME = 15_000;
    /** A shorter cooldown than this is the one before, still shown. */
    private static final long SHORTEST = 30_000;

    private long spawned;
    private long lastCrop;
    private boolean broken;
    private boolean waiting;

    void crop(long now) {
        if (lastCrop > 0 && (now - lastCrop > BREAK || now < lastCrop)) broken = true;
        lastCrop = now;
    }

    /** Seconds since the spawn before, empty when they say nothing about farming. */
    OptionalLong spawn(long now) {
        long since = now - spawned;
        if (spawned > 0 && since >= 0 && since < SAME) return OptionalLong.empty();
        boolean counts = spawned > 0 && since > 0 && !broken && lastCrop >= spawned && now - lastCrop <= BREAK;
        spawned = now;
        broken = false;
        waiting = true;
        return counts ? OptionalLong.of(since / 1000) : OptionalLong.empty();
    }

    /** Seconds from the last spawn to {@code left} seconds from now, once per spawn. */
    OptionalLong cooldown(OptionalLong left, long now) {
        if (!waiting || left.isEmpty()) return OptionalLong.empty();
        long since = now - spawned;
        if (since < 0 || since > SAME) {
            waiting = false;
            return OptionalLong.empty();
        }
        if (left.getAsLong() * 1000 < SHORTEST) return OptionalLong.empty();
        waiting = false;
        return OptionalLong.of(since / 1000 + left.getAsLong());
    }

    /** After a warp nobody knows what spawned meanwhile. */
    void away() {
        spawned = 0;
        waiting = false;
        broken = false;
    }
}
