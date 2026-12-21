package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ChestPatterns {
    /** Source: SkyHanni PowderMiningChatFilter.kt; OBSERVED */
    static final TextPattern FOUND = TextPattern.of("chat.mining.chest_found",
            "(?i)\\s*(?:you(?: have)? )?(?:uncovered|found|discovered) (?:a |the )?(?:treasure|powder) chest!?\\s*",
            "You uncovered a treasure chest!", "You have discovered Powder Chest");
    /** Source: SkyHanni PowderMiningChatFilter.kt; OBSERVED */
    static final TextPattern OPENED = TextPattern.anchored("chat.mining.chest_opened", "CHEST",
            "\\s*(?:(?:TREASURE|POWDER) CHEST(?: (?:LOCKPICKED|OPENED|UNLOCKED))?|CHEST LOCKPICKED)!?\\s*",
            "  CHEST LOCKPICKED ", "  TREASURE CHEST OPENED!  ", "POWDER CHEST LOCKPICKED");
    /** Source: SkyHanni PowderMiningChatFilter.kt; OBSERVED */
    static final TextPattern LOOT = TextPattern.anchored("chat.mining.chest_loot", "LOOT",
            "\\s*LOOT CHEST(?: COLLECTED| OPENED)?!?\\s*", "  LOOT CHEST COLLECTED ", " LOOT CHEST COLLECTED! ");
    // Only indented loot may omit its quantity. Keep model numbers like FTX 3070 intact.
    /** Source: SkyHanni PowderMiningChatFilter.kt; OBSERVED */
    static final TextPattern REWARD = TextPattern.of("chat.mining.chest_reward",
            "(?:\\s*[+•·▪-]?\\s*(?=(?:[^\\d].*? [xX])?(?<amount>\\d{1,15}(?:,\\d{3}){0,4})(?:\\s|$))"
                    + "| {4}(?!REWARDS\\b|.*CHEST\\b))"
                    + "(?:\\k<amount>\\s+)?(?:[^\\p{L}\\d\\s]\uFE0F? )?(?<item>\\p{L}[^:!]*?)(?: [xX]\\k<amount>)?\\s*",
            "    Goblin Egg", "    ⸕ Rough Amber Gemstone x24", "    \uE015 Rough Amber Gemstone x24", "    FTX 3070",
            "+1,234 Gemstone Powder", "Glacite Powder x32", "• 2 Fine Ruby",
            "    Green Goblin Egg", "    Gold Essence x3", "    Gemstone Powder x537", "    Mithril Powder x153",
            "    ❤ Rough Ruby Gemstone x24", "    Wishing Compass x3", "    Treasurite");
    /** Source: SkyHanni PowderMiningChatFilter.kt; OBSERVED */
    static final TextPattern END = TextPattern.of("chat.mining.chest_end",
            "\\s*[-=─━–—▬|]{10,}\\s*", "────────────────", "▬".repeat(64));
    static final List<TextPattern> ALL = List.of(FOUND, OPENED, LOOT, REWARD, END);

    private ChestPatterns() {}
}
