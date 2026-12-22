package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.Arrays;
import java.util.OptionalLong;

/** Times are injected in milliseconds. Repeated snapshots must not shorten an interval. */
final class RechargeRate {
    private final double[] samples = new double[8];
    private int size;
    private int next;
    private long previous = -1;
    private long since;

    void baseline() {
        previous = -1;
    }

    void feed(long charges, long at) {
        if (charges == previous) return;
        long elapsed = at - since;
        if (previous >= 0 && charges > previous && elapsed > 0 && elapsed <= 60_000) {
            samples[next] = elapsed / 1000.0 / (charges - previous);
            next = (next + 1) % samples.length;
            size = Math.min(size + 1, samples.length);
        }
        previous = charges;
        since = at;
    }

    OptionalLong fullIn(long charges, long max) {
        if (size < 2 || charges >= max) return OptionalLong.empty();
        double[] sorted = Arrays.copyOf(samples, size);
        Arrays.sort(sorted);
        double median = (sorted[(size - 1) / 2] + sorted[size / 2]) / 2;
        return OptionalLong.of((long) Math.ceil(median * (max - charges)));
    }
}
