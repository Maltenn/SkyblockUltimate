package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.api.item.GardenIconPatterns.*;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** A raw menu reading has no trustworthy total (-1). Never extrapolate from one. */
record GardenXp(int level, long total, String raw) {
    // XP of each level: NotEnoughUpdates-REPO (MIT), constants/garden.json, commit ac01500e.
    private static final int[] STEP = {0, 70, 70, 140, 240, 600, 1500, 2000, 2500, 3000,
            10000, 10000, 10000, 10000, 10000};
    private static final List<String> ROMAN = List.of("", "I", "II", "III", "IV", "V", "VI", "VII",
            "VIII", "IX", "X", "XI", "XII", "XIII", "XIV", "XV");
    private static final int MAX_LEVEL = STEP.length;

    static int parse(String text) {
        int n = Character.isDigit(text.charAt(0)) ? Integer.parseInt(text) : ROMAN.indexOf(text);
        return n > 0 && n <= MAX_LEVEL ? n : 0;
    }

    private static long start(int level) {
        long xp = 0;
        for (int i = 1; i < level; i++) xp += STEP[i];
        return xp;
    }

    static GardenXp from(long xp) {
        int level = 1;
        while (level < MAX_LEVEL && xp >= start(level + 1)) level++;
        return new GardenXp(level, xp, "");
    }

    static GardenXp read(List<String> lore, Consumer<String> report) {
        if (lore.isEmpty() || !ICON.compiled().matcher(lore.getFirst().strip()).matches()) return null;
        int next = 0;
        boolean max = false;
        for (String text : lore) {
            String line = text.strip();
            var progress = NEXT.compiled().matcher(line);
            if (progress.matches()) next = parse(progress.group("next"));
            else if (MAX.compiled().matcher(line).matches()) max = true;
            else if (max) {
                var amount = OVERFLOW.compiled().matcher(line);
                if (!amount.matches()) continue;
                long xp = GardenTab.number(amount.group("total")).orElseThrow();
                if (xp >= start(MAX_LEVEL)) return from(xp);
                report.accept(line);
                return new GardenXp(MAX_LEVEL, -1, line + " XP");
            } else if (next > 1) {
                var bar = BAR.compiled().matcher(line);
                if (!bar.matches()) continue;
                long current = GardenTab.number(bar.group("current")).orElseThrow();
                long target = GardenTab.number(bar.group("target")).orElseThrow();
                if (target == STEP[next - 1] && current <= target) return from(start(next - 1) + current);
                report.accept("Level " + next + " " + line);
                return new GardenXp(next - 1, -1, bar.group("current") + "/" + bar.group("target") + " XP");
            }
        }
        return null;
    }

    long left() { return total >= 0 && level < MAX_LEVEL ? start(level + 1) - total : -1; }
    long past() { return total >= 0 && level == MAX_LEVEL ? total - start(MAX_LEVEL) : -1; }

    static String number(long n) { return NumberFormat.getIntegerInstance(Locale.US).format(n); }

    String row() {
        String detail = raw;
        if (left() > 0) detail = number(left()) + " XP left";
        if (past() > 0) detail = number(past()) + " past max";
        return "Garden " + ROMAN.get(level) + (detail.isEmpty() ? "" : " · " + detail);
    }
}
