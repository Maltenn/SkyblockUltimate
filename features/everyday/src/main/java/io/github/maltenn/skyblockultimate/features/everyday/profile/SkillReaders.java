package io.github.maltenn.skyblockultimate.features.everyday.profile;

import static io.github.maltenn.skyblockultimate.features.everyday.profile.ProfilePatterns.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import java.util.*;
import java.util.regex.Matcher;

public final class SkillReaders {
    // SkyHanni SkillType.kt and SBO ProfileViewerGui.kt SKILL_AVERAGE_INFO.
    static final List<String> COUNTED = List.of("Farming", "Mining", "Combat", "Foraging", "Fishing",
            "Enchanting", "Alchemy", "Taming", "Carpentry", "Hunting");

    public record Skill(String name, int level, double percent, boolean max) {
        public Skill {
            Objects.requireNonNull(name);
            if (!Double.isFinite(percent)) throw new IllegalArgumentException();
        }
    }

    static OptionalDouble average(Map<String, Skill> skills) {
        double sum = 0;
        for (String name : COUNTED) {
            var s = skills.get(name);
            if (s == null || s.level < 0) return OptionalDouble.empty();
            // A full bar stays full at a level cap and is not another level (Hypixel counts whole levels).
            sum += s.level + (s.max || s.percent >= 100 ? 0 : Math.max(0, s.percent) / 100);
        }
        return OptionalDouble.of(sum / COUNTED.size());
    }

    static Optional<Skill> menu(MenuItem item) {
        var match = MENU.compiled().matcher(item.name().strip());
        if (!match.matches()) return Optional.empty();
        String name = match.group("skill");
        int level = level(match.group("level"));
        double progress = -1;
        for (String line : item.lore()) {
            if (MAX.compiled().matcher(line.strip()).matches()) return Optional.of(new Skill(name, level, -1, true));
            var counter = COUNTER.compiled().matcher(line.strip());
            if (counter.matches()) progress = fraction(counter);
        }
        return Optional.of(new Skill(name, level, progress, false));
    }

    public static Optional<Skill> tab(String line) {
        for (var pattern : List.of(TAB, TAB_MAX, FRACTION)) {
            var m = pattern.compiled().matcher(line.strip());
            if (!m.matches()) continue;
            double pct = pattern == TAB ? Double.parseDouble(m.group("percent")) : pattern == FRACTION ? fraction(m) : -1;
            return Optional.of(new Skill(m.group("skill"), level(m.group("level")), Math.min(100, pct), pattern == TAB_MAX));
        }
        return Optional.empty();
    }

    static Skill action(SkillXpGained xp, Skill old) {
        double pct = xp.percent().orElseGet(() -> ratio(xp.progress().orElse(-1), xp.needed().orElse(0)));
        // At a level cap the bar runs past 100%.
        return new Skill(xp.skill(), old == null ? -1 : old.level, Math.min(100, pct), old != null && old.max);
    }

    private static double fraction(Matcher m) {
        return ratio(amount(m.group("have")), amount(m.group("need")));
    }

    private static double ratio(double have, double need) {
        return need > 0 && have >= 0 ? Math.min(100, 100 * have / need) : -1;
    }

    private static double amount(String raw) {
        String s = raw.replace(",", "");
        int power = "KMB".indexOf(Character.toUpperCase(s.charAt(s.length() - 1))) + 1;
        return power == 0 ? Double.parseDouble(s) : Double.parseDouble(s.substring(0, s.length() - 1)) * Math.pow(1000, power);
    }

    private static int level(String token) {
        if (token == null) return 0;
        if (Character.isDigit(token.charAt(0))) return Integer.parseInt(token);
        int sum = 0, last = 0;
        for (int i = token.length() - 1; i >= 0; i--) {
            int n = switch (token.charAt(i)) { case 'L' -> 50; case 'X' -> 10; case 'V' -> 5; default -> 1; };
            sum += n < last ? -n : n;
            last = n;
        }
        return sum;
    }
}
