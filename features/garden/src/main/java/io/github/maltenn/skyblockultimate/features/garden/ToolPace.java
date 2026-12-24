package io.github.maltenn.skyblockultimate.features.garden;

import java.util.OptionalDouble;

/** XP per second over the last minute of steady farming. Knows nothing until measured, and nothing after a pause. */
final class ToolPace {
    static final long PAUSE = 10_000;
    static final long MEASURE = 20_000;
    private static final long APART = 2_000;
    private static final int SAMPLES = 31;

    private final long[] at = new long[SAMPLES];
    private final double[] sums = new double[SAMPLES];
    private int next;
    private int count;
    private double sum;
    private long latest;

    void reset() {
        next = count = 0;
        sum = 0;
    }

    /** The first gain only starts the clock: nobody knows how long it took. */
    void gain(double xp, long now) {
        if (paused(now)) reset();
        if (count > 0) sum += xp;
        latest = now;
        if (count > 0 && now - at[(next + SAMPLES - 1) % SAMPLES] < APART) return;
        at[next] = now;
        sums[next] = sum;
        next = (next + 1) % SAMPLES;
        count = Math.min(count + 1, SAMPLES);
    }

    OptionalDouble perSecond(long now) {
        if (count == 0 || paused(now)) return OptionalDouble.empty();
        int oldest = (next + SAMPLES - count) % SAMPLES;
        long span = latest - at[oldest];
        double gained = sum - sums[oldest];
        return span < MEASURE || gained <= 0 ? OptionalDouble.empty() : OptionalDouble.of(gained * 1000 / span);
    }

    private boolean paused(long now) {
        return now < latest || now - latest > PAUSE;
    }
}
