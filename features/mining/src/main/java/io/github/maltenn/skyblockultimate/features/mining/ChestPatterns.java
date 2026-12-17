package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Synthetic examples only. Verify all five forms against a Hollows recording. */
final class ChestPatterns {
    static final TextPattern FOUND = TextPattern.of("chat.mining.chest_found",
            "(?i)\\s*(?:you(?: have)? )?(?:uncovered|found|discovered) (?:a |the )?(?:treasure|powder) chest!?\\s*",
            "You uncovered a treasure chest!", "You have discovered Powder Chest");
    static final TextPattern OPENED = TextPattern.anchored("chat.mining.chest_opened", "CHEST",
            "\\s*(?:(?:TREASURE|POWDER) CHEST(?: (?:LOCKPICKED|OPENED|UNLOCKED))?|CHEST LOCKPICKED)!?\\s*",
            "  TREASURE CHEST OPENED!  ", "POWDER CHEST LOCKPICKED");
    static final TextPattern LOOT = TextPattern.anchored("chat.mining.chest_loot", "LOOT",
            "\\s*LOOT CHEST(?: COLLECTED| OPENED)?!?\\s*", " LOOT CHEST COLLECTED! ");
    // Capture the quantity once in either position, then consume it by reference around the item.
    static final TextPattern REWARD = TextPattern.of("chat.mining.chest_reward",
            "\\s*[+•·▪-]?\\s*(?=(?:\\p{L}.*? [xX])?(?<amount>\\d{1,15}(?:,\\d{3}){0,4})(?:\\s|$))"
                    + "(?:\\k<amount>\\s+)?(?<item>\\p{L}.*?)(?: [xX]\\k<amount>)?\\s*",
            "+1,234 Gemstone Powder", "Glacite Powder x32", "• 2 Fine Ruby");
    static final TextPattern END = TextPattern.of("chat.mining.chest_end",
            "\\s*[-=─━–—▬|]{10,}\\s*", "────────────────");
    static final List<TextPattern> ALL = List.of(FOUND, OPENED, LOOT, REWARD, END);

    private ChestPatterns() {}
}
