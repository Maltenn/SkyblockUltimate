package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ChestProfitPatterns {
    private ChestProfitPatterns() {}

    static final List<String> TIERS = List.of("Wood", "Gold", "Diamond", "Emerald", "Obsidian", "Bedrock");
    private static final String TIER = "(?<tier>" + String.join("|", TIERS) + ")";

    /** Source: Skyblocker CroesusProfit.java; OBSERVED */
    static final TextPattern CHEST_NAME = TextPattern.of("menu.chest_profit.chest_name",
            TIER,
            "Wood",
            "Gold",
            "Diamond",
            "Emerald",
            "Obsidian",
            "Bedrock");
    /** Source: Skyblocker ChestValue.java; OBSERVED */
    static final TextPattern CHEST_TITLE = TextPattern.of("menu.chest_profit.chest_title",
            TIER + "(?: Chest)?",
            "Wood",
            "Wood Chest",
            "Gold",
            "Gold Chest",
            "Diamond",
            "Diamond Chest",
            "Emerald",
            "Emerald Chest",
            "Obsidian",
            "Obsidian Chest",
            "Bedrock",
            "Bedrock Chest");
    /** Source: SkyOcean CroesusImpl.kt; OBSERVED */
    static final TextPattern COST_HEADER = TextPattern.of("menu.chest_profit.cost_header",
            "Cost",
            "Cost");
    /** Source: SkyHanni InstanceChestProfit.kt; OBSERVED */
    static final TextPattern KEY = TextPattern.of("menu.chest_profit.key",
            "Dungeon Chest Key",
            "Dungeon Chest Key");
    /** Source: SkyHanni InstanceChestProfit.kt; OBSERVED */
    static final TextPattern NEEDS_KEY = TextPattern.of("menu.chest_profit.needs_key",
            "Requires a Dungeon Chest Key",
            "Requires a Dungeon Chest Key");
    /** Source: SkyHanni InstanceChestProfit.kt; OBSERVED */
    static final TextPattern OPENED = TextPattern.of("menu.chest_profit.opened",
            "Already opened!",
            "Already opened!");
    /** Source: Skyblocker CroesusProfit.java; OBSERVED */
    static final TextPattern BOOK = TextPattern.of("menu.chest_profit.book",
            "Enchanted Book \\((?<name>[A-Za-z ]+) (?<level>[IVXL]+)\\)",
            "Enchanted Book (Ultimate Jerry I)",
            "Enchanted Book (Bank II)",
            "Enchanted Book (No Pain No Gain I)",
            "Enchanted Book (One For All I)",
            "Enchanted Book (Infinite Quiver VI)",
            "Enchanted Book (Thunderlord VII)");
    /** Source: Skyblocker ChestValue.java; OBSERVED */
    static final TextPattern SHARD = TextPattern.of("menu.chest_profit.shard",
            "(?<name>(?!Reroll )[A-Za-z' -]+) Shard(?: x(?<amount>[0-9,]+))?",
            "Apex Dragon Shard x1",
            "Kraken Shard x1",
            "Wither Shard",
            "Scarf Shard",
            "Thorn Shard",
            "Power Dragon Shard");
    /** Source: Skyblocker CroesusProfit.java; OBSERVED */
    static final TextPattern PET = TextPattern.of("menu.chest_profit.pet",
            "\\[Lvl (?<level>\\d+)\\] (?<name>Spirit)",
            "[Lvl 1] Spirit");
    /** Source: Skyblocker ChestValue.java; OBSERVED */
    static final TextPattern OPEN_BUTTON = TextPattern.of("menu.chest_profit.open_button",
            "Open Reward Chest",
            "Open Reward Chest");
    /** Source: SkyHanni CroesusChestTracker.kt; OBSERVED */
    static final TextPattern REROLL_BUTTON = TextPattern.of("menu.chest_profit.reroll_button",
            "Reroll Chest",
            "Reroll Chest");
    /** Source: SkyHanni CroesusChestTracker.kt; OBSERVED */
    static final TextPattern REROLLED = TextPattern.of("menu.chest_profit.rerolled",
            "You already rerolled a chest!",
            "You already rerolled a chest!");
    /** A button that looks like loot. Source: SkyHanni InstanceChestProfit.kt; OBSERVED */
    static final TextPattern REROLL_SHARD = TextPattern.of("menu.chest_profit.reroll_shard",
            "Reroll Shard",
            "Reroll Shard");
    static final List<TextPattern> ALL = List.of(CHEST_NAME, CHEST_TITLE, COST_HEADER, KEY, NEEDS_KEY,
            OPENED, BOOK, SHARD, PET, OPEN_BUTTON, REROLL_BUTTON, REROLLED, REROLL_SHARD);
}
