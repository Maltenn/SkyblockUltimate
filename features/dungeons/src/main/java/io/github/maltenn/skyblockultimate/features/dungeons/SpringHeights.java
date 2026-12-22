package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.TreeMap;

final class SpringHeights {
    interface Store {
        long read(String key);
        void write(String key, long value);
    }

    // Tracker totals cannot be enumerated. Remember the range without assuming a charge cap.
    private static final String MAX = "max_step";
    private final Store store;
    private final TreeMap<Integer, Long> best = new TreeMap<>();

    SpringHeights(Store store) {
        this.store = store;
        long max = store.read(MAX);
        for (int step = 1; step <= max; step++) {
            long height = store.read("height_" + step);
            if (height > 0) best.put(step, height);
        }
    }

    Double blocks(int step) {
        Long value = best.get(step);
        return value == null ? null : value / 10.0;
    }

    boolean record(int step, long tenths) {
        if (tenths <= best.getOrDefault(step, 0L)) return false;
        if (best.isEmpty() || step > best.lastKey()) store.write(MAX, step);
        best.put(step, tenths);
        store.write("height_" + step, tenths);
        return true;
    }

    long mark(long steps, long blocks) {
        if (blocks > 0) {
            for (var entry : best.entrySet()) {
                if (entry.getValue() >= blocks * 10) return entry.getKey();
            }
        }
        return steps;
    }

    void forget() {
        for (int step : best.keySet()) store.write("height_" + step, 0);
        store.write(MAX, 0);
        best.clear();
    }
}
