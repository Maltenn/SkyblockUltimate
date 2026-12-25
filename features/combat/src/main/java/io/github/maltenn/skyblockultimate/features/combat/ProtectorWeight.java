package io.github.maltenn.skyblockultimate.features.combat;

import java.util.ArrayList;
import java.util.List;

final class ProtectorWeight {
    private ProtectorWeight() {}

    static int base(int place, double damage) {
        if (damage <= 0) return 10;
        return switch (place) {
            case 1 -> 200;
            case 2 -> 175;
            case 3 -> 150;
            case 4 -> 125;
            case 5 -> 110;
            case 6, 7, 8 -> 100;
            // The Protector table stops at eighth. Estimate the rest from the Dragon table.
            case 9, 10 -> 90;
            case 11, 12 -> 80;
            default -> 70;
        };
    }

    static long of(int place, double damage, double top, long zealots) {
        return base(place, damage) + Math.min(100, zealots) + (top > 0 ? (long) (50 * damage / top) : 0);
    }

    /** The drops since 0.28, which removed the Golem pets (docs/game/guides/dragons-and-the-end.md). */
    static List<String> reached(long weight) {
        List<String> names = new ArrayList<>();
        if (weight >= 250) names.add("Tier Boost Core (250)");
        if (weight >= 240) {
            names.add("Protection VII (240)");
            names.add("End Stone Protector Shard (240)");
        }
        return List.copyOf(names);
    }
}
