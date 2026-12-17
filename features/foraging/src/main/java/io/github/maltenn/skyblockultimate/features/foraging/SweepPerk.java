package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Pattern;

final class SweepPerk {
    /** Source: SkyHanni HotfData.kt; OBSERVED */
    static final TextPattern LEVEL = TextPattern.of("menu.foraging.sweep_perk_level",
            "^(?i)\\s*Level\\s+(?<level>\\d{1,3})(?:\\s*/\\s*(?<cap>\\d{1,3}))?(?:\\s+.*)?$",
            "Level 13/50", "Level 50", "Level 2/50 (+1)",
            "Level 21/50");
    // Internal value format, not server text.
    private static final Pattern RANK = Pattern.compile(
            "(?im)^\\h*Sweep\\h*:\\h*(?:Level\\h+)?(?<level>\\d{1,3})(?:\\h*/\\h*(?<cap>\\d{1,3}))?(?:\\h+.*)?$");

    record Rank(int level, int cap) {}

    private SweepPerk() {}

    static OptionalInt fromPerksValue(String text) {
        return level(published(text));
    }

    static Optional<Rank> published(String text) {
        return rank(text, RANK);
    }

    private static OptionalInt level(Optional<Rank> rank) {
        return rank.isPresent() ? OptionalInt.of(rank.get().level()) : OptionalInt.empty();
    }

    static OptionalInt fromLore(List<String> lore) {
        return level(menu(lore));
    }

    static Optional<Rank> menu(List<String> lore) {
        for (String line : lore) {
            var level = rank(line, LEVEL.compiled());
            if (level.isPresent()) return level;
        }
        return Optional.empty();
    }

    private static Optional<Rank> rank(String text, Pattern pattern) {
        var m = pattern.matcher(text);
        if (!m.find()) return Optional.empty();
        int level = Integer.parseInt(m.group("level"));
        int cap = m.group("cap") == null ? 50 : Integer.parseInt(m.group("cap"));
        return level <= cap ? Optional.of(new Rank(level, cap)) : Optional.empty();
    }

    static OptionalInt nextCost(int level) {
        return nextCost(level, 50);
    }

    static OptionalInt nextCost(int level, int cap) {
        int n = level + 2;
        return level < 0 || level >= cap ? OptionalInt.empty() : OptionalInt.of(n * n * n);
    }
}
