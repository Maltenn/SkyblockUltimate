package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class DianaGearPatterns {
    private static final String VALUE = "\\+(?<amount>[0-9][0-9,]*(?:\\.[0-9]+)?)";
    /** Source: live 2026-12 recordings and SBO StatsMenuReader.kt; VERIFIED */
    static final TextPattern TITLE = TextPattern.anchored("menu.diana.flat_title", "Flat Bonuses",
            "(?:\\(\\d+/\\d+\\) )?(Magic Find|Tracking) ➜ Flat Bonuses",
            "Magic Find ➜ Flat Bonuses", "Tracking ➜ Flat Bonuses", "(1/2) Magic Find ➜ Flat Bonuses");
    /** Source: live 2026-12 recordings and SBO StatsMenuReader.kt; VERIFIED */
    static final TextPattern FLAT = TextPattern.of("menu.diana.flat_value",
            "\\s*(?:Value|Adds up to): " + VALUE + "\\S*\\s*",
            "Value: +19\uE01A", "Value: +0.5\uE01A", "Value: +2.4\uE01A");
    /** Source: live 2026-12 recordings and SBO StatsMenuReader.kt; VERIFIED */
    static final TextPattern PART = TextPattern.of("menu.diana.flat_part",
            "\\s*" + VALUE + "\\S*\\s+(?<name>.+)", " +19\uE01A Combat Skill", " +5\uE01A Divine Gift");
    /** A list that hides the smaller sources. Source: live 2026-12 recordings and SBO StatsMenuReader.kt; VERIFIED */
    static final TextPattern MORE = TextPattern.anchored("menu.diana.flat_more", "more...",
            "\\s*And \\d+ more\\.\\.\\.\\s*", "And 7 more...", "And 6 more...");
    /** Source: live 2026-12 recordings and SBO EventTasksReader.kt; VERIFIED */
    static final TextPattern PERK = TextPattern.of("menu.diana.perk",
            "\\s*([✓✔✖✗])\\s*(.+?)(?:\\s+\\((\\d+)/(\\d+)\\))?",
            "✔ Diana's Favor (3/3)", "✖ Elusive Hunter (0/2)", "✖ Storied Stinger (3/5)",
            "✓ Diana's Favor", "✗ Elusive Hunter");
    /** Source: live 2026-12 recordings and Skysoft items.json; VERIFIED */
    static final TextPattern FIND = TextPattern.anchored("lore.diana.mythological_find", "Magic Find on",
            ".*?" + VALUE + "\uE01A Magic Find on \uE07E Mythological mobs(?:[.,].*| and .+|$)",
            "+5\uE01A Magic Find on \uE07E Mythological mobs,",
            "+10\uE01A Magic Find on \uE07E Mythological mobs,",
            "Grants +5\uE01A Magic Find on \uE07E Mythological mobs.",
            "Grants +9.2\uE01A Magic Find on \uE07E Mythological mobs.",
            "Grants +5\uE01A Magic Find on \uE07E Mythological mobs and causes Griffin");
    /** Source: Skysoft items.json, the ability of the Golden Fleece; OBSERVED */
    static final TextPattern BURROW = TextPattern.anchored("lore.diana.burrow_tracking", "Tracking on Griffin Burrows",
            ".*?" + VALUE + "\uE077 Tracking on Griffin Burrows\\..*",
            "Grants +15\uE077 Tracking on Griffin Burrows.");
    /** Source: live 2026-12 recordings; VERIFIED */
    static final TextPattern TIERS = TextPattern.anchored("lore.diana.bestiary_tiers", "Mythological Bestiary Tiers:",
            "\\s*\uE07E Mythological Bestiary Tiers: ([0-9,]+)\\s*", "\uE07E Mythological Bestiary Tiers: 129",
            "\uE07E Mythological Bestiary Tiers: 0");
    /** Source: live 2026-12 recordings; VERIFIED */
    static final TextPattern CHAIN = TextPattern.anchored("lore.diana.chain_length", "Maximum Burrow Chain Length:",
            ".*Maximum Burrow Chain Length: (\\d+).*", "Maximum Burrow Chain Length: 8",
            "Maximum Burrow Chain Length: 4", "Maximum Burrow Chain Length: 6");
    /** Source: live 2026-12 recordings; VERIFIED */
    static final TextPattern SET = TextPattern.anchored("lore.diana.tiered", "Tiered Bonus: Unearthed",
            ".*Tiered Bonus: Unearthed \\((\\d+)/8\\).*", "Tiered Bonus: Unearthed (0/8)");
    static final java.util.regex.Pattern IDS = java.util.regex.Pattern.compile("[,\\s]+");
    /** Source: live 2026-12 recordings, SkyHanni StorageApi.kt and ChestValue.kt; VERIFIED */
    static final TextPattern STORAGE = TextPattern.of("menu.diana.storage",
            "(?:Ender Chest(?: \\(\\d+/\\d+\\))?|.+ Backpack(?: ✦)? \\(Slot #\\d+\\)|Personal Vault)",
            "Ender Chest", "Ender Chest (1/9)", "Jumbo Backpack (Slot #2)", "Small Backpack ✦ (Slot #9)", "Personal Vault");
    /** Source: live 2026-12 recordings; VERIFIED */
    static final TextPattern AUTOPET = TextPattern.anchored("menu.diana.autopet", "Autopet",
            "(?:\\(\\d+/\\d+\\) )?Autopet.*", "Autopet");
    /** Source: live 2026-12 recordings; VERIFIED */
    static final TextPattern RULE = TextPattern.anchored("menu.diana.autopet_rule", "Autopet Rule #",
            "\\s*Autopet Rule #.*", "Autopet Rule #3");
    /** Source: live 2026-12 recordings; VERIFIED */
    static final TextPattern RULE_WHEN = TextPattern.anchored("menu.diana.autopet_when", "When:", "\\s*When:\\s*", "When:");
    /** Source: SBO PetRulesReader.kt, the live line for another pet has the same shape; OBSERVED */
    static final TextPattern RULE_GRIFFIN = TextPattern.anchored("menu.diana.autopet_griffin", "Equip:",
            // The star of a favourite: Skyblocker ChoosePetLevelAdder.java.
            "\\s*Equip: (?:⭐ ?)?(?:\\[Lvl \\d+\\] )?Griffin(?: ✦)?\\s*", "Equip: [Lvl 100] Griffin", "Equip: [Lvl 100] Griffin ✦",
            "Equip: ⭐ [Lvl 100] Griffin");
    /** Source: SBO PetRulesReader.kt, the live line for another item has the same shape; OBSERVED */
    static final TextPattern RULE_FISH = TextPattern.anchored("menu.diana.autopet_fish", "Held Item:",
            "\\s*Held Item: Four-Eyed Fish\\s*", "Held Item: Four-Eyed Fish");
    /** Source: SBO PetRulesReader.kt and Skysoft items.json (HEPHAESTUS_RELIC), the live line for another item has the same shape; OBSERVED */
    static final TextPattern RULE_RELIC = TextPattern.anchored("menu.diana.autopet_relic", "Held Item:",
            "\\s*Held Item: Hephaestus [A-Za-z ]+\\s*", "Held Item: Hephaestus Relic");
    /** Source: SBO PetRulesReader.kt names this condition; OBSERVED */
    static final TextPattern RULE_COMBAT = TextPattern.of("menu.diana.autopet_combat", "(?i).*enter(?:ing)? combat.*",
            "You enter combat.");
    /** Source: live 2026-12 recordings; VERIFIED */
    static final TextPattern RULE_OFF = TextPattern.anchored("menu.diana.autopet_off", "RULE IS DISABLED",
            ".*RULE IS DISABLED.*", "RULE IS DISABLED!");
    /** Source: SBO PetRulesReader.kt looks for these words; OBSERVED, whole sentence unknown */
    static final TextPattern RULE_BURROW = TextPattern.of("menu.diana.autopet_burrow", "(?i).*Griffin Burrow.*",
            "Griffin Burrow");
    /** Source: SBO PetRulesReader.kt looks for these words; OBSERVED, whole sentence unknown */
    static final TextPattern RULE_KILL = TextPattern.of("menu.diana.autopet_kill", "(?i).*Mythological Mob.*",
            "Mythological Mob");
    static final List<TextPattern> ALL = List.of(AUTOPET, RULE, RULE_WHEN, RULE_GRIFFIN, RULE_FISH, RULE_RELIC, RULE_COMBAT, RULE_OFF, RULE_BURROW,
            RULE_KILL, STORAGE, TITLE, FLAT, PART, MORE, PERK, FIND, BURROW, TIERS, CHAIN, SET);

    static String source(TextPattern key) {
        if (key == STORAGE) return "SkyHanni StorageApi.kt and ChestValue.kt";
        if (key.key().toString().contains("menu.diana.autopet")) return "SBO PetRulesReader.kt";
        if (key == PERK) return "SBO EventTasksReader.LINE";
        if (key == TITLE || key == FLAT || key == PART || key == MORE) return "SBO StatsMenuReader.kt";
        return "Skysoft item_list/items.json";
    }
}
