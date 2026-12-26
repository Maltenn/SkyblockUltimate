package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Digging;

/**
 * When the server has most likely broken the block being mined: it hears of the start half a ping later and then needs
 * the ticks of our table at the speed it runs. Whatever makes that a guess ends the cue for this block; the next block
 * starts clean.
 */
final class BreakCue {
    /** Fewer ticks than this is an instant break: the block is gone before anybody could look. */
    private static final int FEWEST_TICKS = 4;
    /** A server this slow stutters, and no average tells when its next tick comes. */
    private static final double LOWEST_TPS = 10;
    /** A longer step than this is a freeze of the game. */
    private static final long LONGEST_STEP = 250;
    /** The block should be gone half a ping after the cue. Still there well after that: our time was wrong. */
    private static final long PATIENCE = 500;

    private Digging current;
    private boolean spoiled;
    private double done;
    private long ping;
    private long counted;
    private long last;
    private long cueAt;
    private long holdUntil;
    private boolean fixed;

    /**
     * Called every tick.
     *
     * @param ticks how long the block takes at the speed of now, 0 when unknown
     * @param tps the server's speed, 0 when unknown
     * @param roundTrip the ping in milliseconds, negative when unknown
     * @return whether the server has most likely broken the block
     */
    boolean tick(long now, Digging digging, long ticks, double tps, long roundTrip) {
        if (digging == null) {
            current = null;
            return false;
        }
        if (!digging.equals(current)) {
            current = digging;
            spoiled = false;
            done = 0;
            cueAt = 0;
            ping = roundTrip;
            counted = digging.sinceMillis() + Math.max(0, roundTrip) / 2;
            last = digging.sinceMillis();
        }
        long step = now - last;
        last = now;
        if (ticks < FEWEST_TICKS || !(tps >= LOWEST_TPS) || roundTrip < 0 || step < 0 || step > LONGEST_STEP
                || now < holdUntil) spoiled = true;
        if (spoiled) return false;
        if (now > counted) {
            // In parts of the block, so that a speed that changes halfway counts only from then on.
            done += (now - counted) * Math.min(20, tps) / 1000 / ticks;
            counted = now;
        }
        if (done < 1 - 1e-9) return false;
        if (cueAt == 0) cueAt = now;
        if (now - cueAt > ping / 2 + PATIENCE) spoiled = true;
        return !spoiled;
    }

    /** No cue for the block being mined now. */
    void spoil() {
        spoiled = true;
    }

    /**
     * No cue for a while: the speed on screen is not the real one yet, or something else may take the block.
     *
     * @param whateverIsRead whether a new speed does not end it early
     */
    void hold(long until, boolean whateverIsRead) {
        holdUntil = Math.max(holdUntil, until);
        fixed |= whateverIsRead;
        spoiled = true;
    }

    /** The tab list showed a new Mining Speed: it is up to date again. */
    void speedRead(long now) {
        if (now >= holdUntil) fixed = false;
        if (!fixed) holdUntil = 0;
    }

    void reset() {
        current = null;
        holdUntil = 0;
        fixed = false;
    }
}
