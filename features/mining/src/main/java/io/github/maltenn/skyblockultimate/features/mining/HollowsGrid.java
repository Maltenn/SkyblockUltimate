package io.github.maltenn.skyblockultimate.features.mining;

import java.util.BitSet;
import java.util.List;

final class HollowsGrid {
    static final int SIDE = 32, TOTAL = SIDE * SIDE;
    private static final double STEP = (ZoneMap.HIGH - ZoneMap.LOW) / SIDE;
    private final BitSet visited = new BitSet(TOTAL);
    private final Runnable changed;

    HollowsGrid() { this(() -> {}); }
    HollowsGrid(Runnable changed) { this.changed = changed; }

    static int cell(double coordinate) {
        return Math.clamp((int) Math.floor((coordinate - ZoneMap.LOW) / STEP), 0, SIDE - 1);
    }

    static int index(double x, double z) { return cell(z) * SIDE + cell(x); }
    static double centre(int c) { return ZoneMap.LOW + (c + .5) * STEP; }

    static List<HollowsZone> zones(ZoneMap map) {
        var zones = new HollowsZone[TOTAL];
        for (int i = 0; i < TOTAL; i++) zones[i] = map.topZone(centre(i % SIDE), centre(i / SIDE));
        return List.of(zones);
    }

    void mark(int i) {
        if (visited.get(i)) return;
        visited.set(i);
        changed.run();
    }

    BitSet snapshot() { return (BitSet) visited.clone(); }
    int count() { return visited.cardinality(); }
    int percent() { return count() * 100 / TOTAL; }
}
