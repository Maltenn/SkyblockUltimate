package io.github.maltenn.skyblockultimate.features.combat;

import java.util.Arrays;

/** Rolling lifetime estimate. Only re-sort on disappearance. */
final class CocoonTimes {
    private final double[] samples = new double[20];
    private int size;
    private int next;
    private double median;

    void record(double seconds) {
        if (!(seconds >= 1 && seconds <= 30)) return;
        samples[next] = seconds;
        next = (next + 1) % samples.length;
        size = Math.min(samples.length, size + 1);
        double[] sorted = Arrays.copyOf(samples, size);
        Arrays.sort(sorted);
        median = Math.clamp((sorted[(size - 1) / 2] + sorted[size / 2]) / 2, 2, 15);
    }

    double estimate() {
        return estimate(6.4);
    }

    double estimate(double fallback) {
        return size < 3 ? fallback : median;
    }

    void clear() {
        size = next = 0;
    }
}
