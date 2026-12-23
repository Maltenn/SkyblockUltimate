package io.github.maltenn.skyblockultimate.features.combat;

import java.util.List;
import java.util.Map;

final class FactionTitles {
    // KeyTier already owns the shared reputation thresholds.
    private static final List<String> TITLES = List.of("Neutral", "Friendly", "Trusted", "Honored", "Hero");
    static final Map<String, Integer> QUEST = Map.of("D", 30, "C", 50, "B", 75, "A", 100, "S", 125);
    static final int MINIBOSS = 20;
    private static final KeyTier[] TIERS = KeyTier.values();

    static int reward(KeyTier tier) { return 10 * tier.number; }

    static KeyTier next(long rep) {
        for (var tier : TIERS) if (tier.gate > rep) return tier;
        return null;
    }

    static String title(long rep) {
        var next = next(rep);
        return TITLES.get(next == null ? TITLES.size() - 1 : next.ordinal() - 1);
    }

    private FactionTitles() {}
}
