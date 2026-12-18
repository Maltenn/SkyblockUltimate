package io.github.maltenn.skyblockultimate.features.combat;

/** One symbol's fight history. Only uninterrupted losses teach the next interval. */
final class StackClock {
    enum Change { GAINED, LOST, FULL, EMPTY, NONE }

    private int max;
    private long decay, measured, count, peak, anchor, held, fullSince;
    private long lastLoss = -1;

    StackClock(int max, double seconds) {
        configure(max, seconds, 0);
    }

    void configure(int maximum, double seconds, long now) {
        if (count > 0 && full() && count < maximum) held = millisAtMax(now);
        if (count > 0 && !full() && count >= maximum) fullSince = now;
        max = maximum;
        decay = Math.round(seconds * 1000);
    }

    Change accept(long next, long now) {
        if (next == count) {
            if (next > 0 && nextLossMillis(now) == 0) anchor = now;
            return Change.NONE;
        }
        if (next == 0) {
            clear();
            return Change.EMPTY;
        }
        boolean gained = next > count;
        boolean wasFull = full();
        if (wasFull && next < max) held = millisAtMax(now);
        count = next;
        peak = Math.max(peak, count);
        anchor = now;
        if (!gained && lastLoss >= 0 && now > lastLoss) measured = now - lastLoss;
        lastLoss = gained ? -1 : now;
        if (!wasFull && full()) {
            fullSince = now;
            return Change.FULL;
        }
        return gained ? Change.GAINED : Change.LOST;
    }

    long nextLossMillis(long now) {
        long interval = lastLoss >= 0 && measured > 0 ? measured : decay;
        return count == 0 ? 0 : Math.max(0, anchor + interval - now);
    }

    long count() { return count; }
    long peak() { return peak; }
    boolean full() { return count >= max; }
    boolean decaying() { return lastLoss >= 0; }
    long millisAtMax(long now) { return held + (full() ? Math.max(0, now - fullSince) : 0); }

    void clear() {
        count = peak = held = anchor = fullSince = 0;
        lastLoss = -1;
    }
}
