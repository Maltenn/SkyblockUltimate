package io.github.maltenn.skyblockultimate.features.world;

import java.util.ArrayList;
import java.util.List;

final class SnakeTiming {
    private final List<Long> samples = new ArrayList<>();
    private long median;

    void record(long ms) {
        if (ms < 300 || ms > 30_000) return;
        append(samples, ms);
        if (samples.size() >= 3) median = median(samples);
    }

    int count() { return samples.size(); }
    long median() { return median; }
    long remaining(long elapsed) { return Math.max(0, median - elapsed); }

    static void append(List<Long> window, long ms) {
        if (window.size() == 12) window.removeFirst();
        window.add(ms);
    }

    static long median(List<Long> values) {
        var ordered = new ArrayList<>(values);
        ordered.sort(null);
        int n = ordered.size();
        return (ordered.get((n - 1) / 2) + ordered.get(n / 2)) / 2;
    }
}
