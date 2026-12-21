package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class CraftPlanPatterns {
    private CraftPlanPatterns() {}

    /** Source: SkyHanni SuperCraftFeatures.kt (inventory.supercrafting.craft.new), Skysoft SkyBlockSupercrafts.kt; OBSERVED */
    static final TextPattern CRAFTED = TextPattern.anchored("chat.items.supercrafted", "You Supercrafted ",
            "You Supercrafted (?<item>\\S.*?)" + "(?: x(?<amount>[0-9][0-9,]*))?!",
            "You Supercrafted Enchanted Ender Pearl!", "You Supercrafted Enchanted Mithril x3!");
    /** Source: recording 2026-12-14_09-51-05; VERIFIED */
    static final TextPattern TIER = TextPattern.of("menu.items.collection_tier",
            "(?<collection>.+) (?<tier>[IVXLCDM]+)", "Cactus II", "Glacite VIII", "Ice X");
    /** Source: recording 2026-12-14_09-51-05; VERIFIED */
    static final TextPattern PROGRESS = TextPattern.of("lore.items.collection_progress",
            "Progress: (?<percent>[0-9]+(?:\\.[0-9]+)?)%", "Progress: 100%", "Progress: 62%", "Progress: 70.8%");
    /** Source: recording 2026-12-14_09-51-05; VERIFIED */
    static final TextPattern COUNT = TextPattern.of("lore.items.collection_count",
            " *(?<have>[0-9][0-9,]*)/(?<need>[0-9][0-9,]*(?:\\.[0-9]+)?[kKmMbB]?)",
            "                          176,942/250k", "                          1,371,960/100");
    /** Source: recording 2026-12-14_09-51-05; VERIFIED */
    static final TextPattern REWARDS = TextPattern.of("lore.items.collection_rewards", "Rewards:", "Rewards:");
    /** Source: recording 2026-12-14_09-51-05; VERIFIED */
    static final TextPattern RECIPE = TextPattern.of("lore.items.collection_recipe",
            " *(?<item>\\S.*) Recipes?", "  Frozen Scythe Recipe", "  Enchanted Cactus Green Recipe",
            "  Hard Stone Minion Recipes");
    /** Source: recording 2026-12-14_09-51-05; VERIFIED */
    static final TextPattern WRAP = TextPattern.of("lore.items.collection_recipe_wrap", " *Recipes?", "  Recipe");

    static final List<TextPattern> ALL = List.of(CRAFTED, TIER, PROGRESS, COUNT, REWARDS, RECIPE, WRAP);
}
