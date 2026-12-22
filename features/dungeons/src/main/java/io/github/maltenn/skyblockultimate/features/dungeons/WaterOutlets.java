package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.*;

final class WaterOutlets {
    static final List<String> COLORS = List.of("purple", "orange", "blue", "green", "red");
    private final int[] confirmed = {-1, -1, -1, -1, -1};

    record Mapping(int[] gates, boolean exact) {}

    void confirm(int outlet, int gate) {
        for (int i = 0; i < 5; i++) if (confirmed[i] == gate) confirmed[i] = -1;
        confirmed[outlet] = gate;
    }

    Mapping resolve(int[] wool) {
        int[] gates = {-1, -1, -1, -1, -1};
        int used = 0;
        for (int[] evidence : List.of(wool, confirmed)) {
            for (int i = 0; i < 5; i++) {
                int gate = evidence[i];
                if (gates[i] < 0 && gate >= 0 && (used & (1 << gate)) == 0) {
                    gates[i] = gate;
                    used |= 1 << gate;
                }
            }
        }
        boolean exact = used == 31;
        for (int i = 0; i < 5; i++) {
            if (gates[i] >= 0) continue;
            int gate = (used & (1 << i)) == 0 ? i : Integer.numberOfTrailingZeros(~used);
            gates[i] = gate;
            used |= 1 << gate;
        }
        return new Mapping(gates, exact);
    }

    static String wool(int gate) { return "minecraft:" + COLORS.get(gate) + "_wool"; }
}
