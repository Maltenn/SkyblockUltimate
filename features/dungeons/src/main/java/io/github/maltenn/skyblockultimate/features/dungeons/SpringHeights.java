package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.TreeMap;

final class SpringHeights {
    interface Store {
        long read(String key);
        void write(String key, long value);
    }

    // Tracker totals cannot be enumerated. Remember the range without assuming a charge cap.
    private static final String MAX = "max_step";
    /** Blocks by step from Odin SpringBoots.kt (BSD-3-Clause, notice in boss_places.LICENSE.txt), unverified live. */
    private static final double[] KNOWN = {0, 3, 6.5, 9, 11.5, 13.5, 16, 18, 19, 20.5, 22.5, 25, 26.5, 28, 29, 30, 31, 33,
            34, 35.5, 37, 38, 39.5, 40, 41, 42.5, 43.5, 44};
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

    /** What others measured, for a charge this player has not jumped with yet. */
    static Double known(int level) {
        if (level <= 0) return null;
        // One block more for each step from here on, up to 61.
        return level < KNOWN.length ? KNOWN[level] : Math.min(61.0, KNOWN[KNOWN.length - 1] + level - KNOWN.length + 1);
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
