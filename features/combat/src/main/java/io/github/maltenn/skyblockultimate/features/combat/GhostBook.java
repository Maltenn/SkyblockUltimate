package io.github.maltenn.skyblockultimate.features.combat;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.stream.Collectors;

final class GhostBook {
    static final List<String> ITEMS = List.of("Sorrow", "Plasma", "Volta", "Ghostly Boots");
    // Source: SkyHanni GhostTracker.kt (jump guard)
    static final int MAX_JUMP = 50;
    static final int MIN_COINS = 2; // Exclude the one-coin Talisman of Coins gain.
    // Source: SkyHanni GhostTracker.kt (XP cap)
    private static final int MAX_XP = 10_000;

    record Bestiary(String level, OptionalLong kills, boolean max) {}

    enum Source { BESTIARY, XP, NONE }

    private GhostBook() {}

    static Optional<Bestiary> read(List<String> widgetLines) {
        for (String line : widgetLines) {
            var match = GhostPatterns.BESTIARY.compiled().matcher(line.strip());
            if (match.matches()) {
                boolean max = match.group("max") != null;
                OptionalLong kills = max ? OptionalLong.empty()
                        : OptionalLong.of(Long.parseLong(match.group("kills").replace(",", "")));
                return Optional.of(new Bestiary(match.group("level"), kills, max));
            }
        }
        return Optional.empty();
    }

    static long bestiaryKills(Bestiary b, OptionalLong saved) {
        if (b.max() || saved.isEmpty()) return 0;
        long change = b.kills().orElseThrow() - saved.getAsLong();
        return change > 0 && change <= MAX_JUMP ? change : 0;
    }

    static boolean recent(long now, long seen) {
        return now >= seen && now - seen <= 60_000;
    }

    static Source source(String setting, boolean lineSeen, boolean max) {
        return switch (setting) {
            case "bestiary" -> lineSeen ? Source.BESTIARY : Source.NONE;
            case "xp" -> Source.XP;
            default -> lineSeen && !max ? Source.BESTIARY : Source.XP;
        };
    }

    static boolean mobCoins(long difference, boolean menuOpen, long cap) {
        return !menuOpen && difference >= MIN_COINS && difference <= cap;
    }

    static boolean combatXp(String skill, double gained) {
        return skill.equals("Combat") && gained > 0 && gained <= MAX_XP;
    }

    static String drops(Map<String, Long> counts) {
        return ITEMS.stream().filter(item -> counts.getOrDefault(item, 0L) > 0)
                .map(item -> item + " " + counts.get(item)).collect(Collectors.joining(" · "));
    }
}
