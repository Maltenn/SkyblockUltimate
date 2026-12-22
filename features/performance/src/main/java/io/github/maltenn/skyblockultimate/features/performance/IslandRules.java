package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import java.util.Set;

final class IslandRules {
    record Rule(boolean players, boolean mobs, boolean stands, boolean frames, boolean items) {}

    static final Rule OFF = new Rule(false, false, false, false, false);
    private static final Rule ALL = new Rule(true, true, true, true, true);

    // GameSession publishes the raw mode. Accept both modes and ids from the bundled island list.
    private static final Set<String> OTHER_ISLANDS = Set.of(
            "private_island", "dynamic", "farming_islands", "farming_1", "the_park", "foraging_1",
            "galatea", "foraging_2", "torrhus_canyon", "foraging_3", "gold_mine", "mining_1",
            "deep_caverns", "mining_2", "crystal_hollows", "glacite_mineshafts", "mineshaft",
            "spiders_den", "combat_1", "the_end", "combat_3", "backwater_bayou", "fishing_1",
            "jerrys_workshop", "winter", "the_rift", "rift", "dark_auction", "safari", "lotus_atoll");

    private IslandRules() {}

    static boolean armor(String island, String where) {
        return "everywhere".equals(where) || PerformanceLimits.BUSY.contains(Islands.id(island));
    }

    static boolean protectBossEffects(String island) {
        return "dungeon".equals(island) || "kuudra".equals(island) || "kuudras_hollow".equals(island);
    }

    static Rule forIsland(String island, String where) {
        if (island == null) return OFF;
        if (island.equals("mining_3")) island = "dwarven_mines";
        if (PerformanceLimits.BUSY.contains(island)) return ALL;
        if (!"everywhere".equals(where)) return OFF;
        return switch (island) {
            case "dungeon" -> new Rule(false, false, true, false, true);
            case "kuudras_hollow", "kuudra" -> new Rule(false, false, true, true, true);
            case "garden" -> new Rule(true, false, true, true, true);
            default -> OTHER_ISLANDS.contains(island) ? ALL : OFF;
        };
    }
}
