package io.github.maltenn.skyblockultimate.features.combat;

import java.util.ArrayDeque;

final class LaserTiming {
    private final ArrayDeque<Double> recent = new ArrayDeque<>();
    private double median;

    void add(double seconds) {
        if (!(seconds >= 3 && seconds <= 20)) return;
        if (recent.size() == 5) recent.removeFirst();
        recent.addLast(seconds);
        var sorted = recent.stream().sorted().toList();
        int n = sorted.size();
        median = Math.clamp((sorted.get((n - 1) / 2) + sorted.get(n / 2)) / 2, 4, 15);
    }

    boolean learned() {
        return recent.size() >= 2;
    }

    double length(long defaultTenths) {
        return learned() ? median : defaultTenths / 10.0;
    }
}
