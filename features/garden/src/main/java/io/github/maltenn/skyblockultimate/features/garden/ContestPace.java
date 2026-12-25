package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.features.garden.ContestRead.Bracket;
import java.util.*;

final class ContestPace {
    private ContestPace() {}

    // Stable order for the per-crop tracker labels.
    static final List<String> CROPS = List.of("Wheat", "Carrot", "Potato", "Pumpkin", "Melon",
            "Mushroom", "Cactus", "Sugar Cane", "Nether Wart", "Cocoa Beans", "Sunflower", "Moonflower", "Wild Rose");

    static String crop(String raw) {
        String name = ContestRead.clean(raw.strip());
        if (name.equals("Melon Slice")) return "Melon";
        return CROPS.contains(name) ? name : "";
    }

    // docs/game/guides/jacobs-contests.md, best first as in ContestRead.Bracket.
    static Bracket placement(double top, boolean goated) {
        if (top <= 0) return null;
        if (top <= (goated ? 5 : 2)) return Bracket.DIAMOND;
        if (top <= (goated ? 10 : 5)) return Bracket.PLATINUM;
        if (top <= (goated ? 20 : 10)) return Bracket.GOLD;
        if (top <= (goated ? 40 : 30)) return Bracket.SILVER;
        return top <= (goated ? 70 : 60) ? Bracket.BRONZE : null;
    }

    static Bracket target(String choice, Bracket from) {
        if (!choice.equals("next")) return Bracket.valueOf(choice.toUpperCase(Locale.ROOT));
        if (from == null) return Bracket.BRONZE;
        return from == Bracket.DIAMOND ? null : Bracket.values()[from.ordinal() - 1];
    }

    static long median(long[] amounts) {
        Arrays.sort(amounts);
        int mid = amounts.length / 2;
        long low = amounts[(amounts.length - 1) / 2];
        return low + (amounts[mid] - low) / 2;
    }

    /**
     * Farming Fortune missing for a rate this many times the present one. A crop's yield grows with
     * 100 + fortune, so a measured rate and fortune need no table of drops.
     */
    static long fortune(double times, double fortune) {
        if (!(times > 1) || !(fortune >= 0) || times > 100) return 0;
        return (long) Math.ceil((100 + fortune) * (times - 1) - 1e-6);
    }

    static long needed(long goal, long count, long seconds) {
        return seconds <= 0 || count >= goal ? 0 : (long) Math.ceil((goal - count) * 60.0 / seconds);
    }

    static long project(long count, long pace, long seconds) {
        return Math.round(count + pace * (double) seconds / 60);
    }
}
