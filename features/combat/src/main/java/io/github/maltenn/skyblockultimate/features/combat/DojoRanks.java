package io.github.maltenn.skyblockultimate.features.combat;

import java.util.*;

final class DojoRanks {
    /** SkyHanni DojoQuest.kt and docs/game/crimson-kuudra-rift.md. */
    static final List<String> RANKS = List.of("F", "D", "C", "B", "A", "S");
    private static final String[] BELTS = {"White", "Yellow", "Green", "Blue", "Brown", "Black"};
    private static final long[] THRESHOLDS = {0, 1000, 2000, 4000, 6000, 7000};

    record Band(String name, String next, long remaining) {}

    static Band rank(long score) {
        int i = (int) (Math.clamp(score, 0L, 1000L) / 200);
        return new Band(RANKS.get(i), i == 5 ? "" : RANKS.get(i + 1), i == 5 ? 0 : 200L * (i + 1) - score);
    }

    static Band belt(long total) {
        int i = 0;
        while (i < 5 && total >= THRESHOLDS[i + 1]) i++;
        return new Band(BELTS[i], i == 5 ? "" : BELTS[i + 1], i == 5 ? 0 : THRESHOLDS[i + 1] - total);
    }

    static String gain(Map<DojoTest, Long> scores) {
        long cheapest = Long.MAX_VALUE;
        String choice = "";
        for (var test : DojoTest.values()) {
            var band = rank(scores.getOrDefault(test, 0L));
            if (band.remaining > 0 && band.remaining < cheapest) {
                cheapest = band.remaining;
                choice = test + " to " + band.next + " (+" + cheapest + ")";
            }
        }
        return choice;
    }

    private DojoRanks() {}
}
