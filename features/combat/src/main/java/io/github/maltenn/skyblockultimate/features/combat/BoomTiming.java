package io.github.maltenn.skyblockultimate.features.combat;

import java.util.ArrayDeque;
import java.util.stream.Collectors;

final class BoomTiming {
    private final ArrayDeque<Double> samples = new ArrayDeque<>();
    private double median;

    static boolean valid(double seconds) {
        return seconds >= 1 && seconds <= 10;
    }

    void add(double seconds) {
        if (!valid(seconds)) return;
        if (samples.size() == 5) samples.removeFirst();
        samples.addLast(seconds);
        var sorted = samples.stream().sorted().toList();
        int n = sorted.size();
        median = (sorted.get((n - 1) / 2) + sorted.get(n / 2)) / 2;
    }

    boolean learned() {
        return samples.size() >= 2;
    }

    double length(long defaultTenths) {
        return learned() ? median : defaultTenths / 10.0;
    }

    String encode() {
        return samples.stream().map(Object::toString).collect(Collectors.joining(","));
    }

    static BoomTiming decode(String label) {
        var timing = new BoomTiming();
        if (label == null || label.isBlank() || label.length() > 256) return timing;
        for (String part : label.split(",")) {
            try {
                timing.add(Double.parseDouble(part));
            } catch (NumberFormatException ignored) {
                // A damaged entry need not discard the other fights.
            }
        }
        return timing;
    }
}
