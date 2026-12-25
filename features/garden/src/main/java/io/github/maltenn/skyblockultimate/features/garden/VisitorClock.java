package io.github.maltenn.skyblockultimate.features.garden;

/**
 * When the visitor queue will be full, and when the next visitor is due while it is. The tab list only says
 * "Queue Full!" then, but the game keeps counting: whoever makes room after that time gets the next one at once.
 * Every broken crop takes a tenth of a second off that wait and every pest half a minute (SkyHanni
 * GardenVisitorTimer.kt), so this is an estimate.
 */
final class VisitorClock {
    private static final double PER_BLOCK = 0.1;
    private static final double PER_PEST = 30;

    private long interval;
    private long places;
    private long count = -1;
    private long next = -1;
    private boolean full;
    /** Seconds until the visitor behind a full queue is due, -1 while unknown. */
    private double behind = -1;
    private double speed = 1;
    private long last;
    private double pests;

    long interval() {
        return interval;
    }

    long places() {
        return places;
    }

    /** What an earlier visit found out. */
    void learn(long savedInterval, long savedPlaces) {
        if (interval == 0) interval = savedInterval;
        if (places == 0) places = savedPlaces;
    }

    /** After a warp the first count is a baseline: nobody arrived just then. */
    void arrived() {
        count = -1;
    }

    void pestKilled() {
        pests += PER_PEST;
    }

    /** Room was made and filled between two looks at the tab list: the queue never seemed to have a free place. */
    void replaced(long now) {
        if (!full) return;
        behind = interval > 0 ? interval : -1;
        pests = 0;
        last = now;
    }

    /** @param seconds what the tab list says until the next visitor, -1 when it does not */
    void read(long visitors, long seconds, boolean isFull, long now) {
        if (!isFull && seconds < 0) return; // the line can be missing for a moment
        boolean came = count >= 0 && visitors == count + 1;
        if (isFull) {
            places = visitors;
            if (came && !full) {
                behind = interval > 0 ? interval : -1;
                pests = 0;
                last = now;
            }
        } else {
            // The full wait shows right after somebody came.
            if (came) interval = seconds;
            behind = -1;
        }
        full = isFull;
        count = visitors;
        next = seconds;
    }

    /** @return whether the visitor behind the full queue became due just now */
    boolean tick(long now, double blocksPerSecond) {
        speed = 1 + PER_BLOCK * Math.max(0, blocksPerSecond);
        double before = behind;
        if (full && behind > 0 && last > 0) behind = Math.max(0, behind - (now - last) / 1000.0 * speed - pests);
        pests = 0;
        last = now;
        return before > 0 && behind == 0;
    }

    /** Seconds until no more visitors fit, at the pace of the last tick. */
    long fullIn() {
        if (full || interval <= 0 || places <= 0 || next < 0 || count < 0 || count >= places) return -1;
        return (long) Math.ceil((next + interval * (places - count - 1)) / speed);
    }

    /** Seconds until the next visitor is due behind a full queue, 0 once one is. */
    long behindIn() {
        return full && behind >= 0 ? (long) Math.ceil(behind / speed) : -1;
    }
}
