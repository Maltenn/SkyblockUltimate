package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class EnderNodePatterns {
    /** Source: SkyHanni EnderNodeTracker.kt combat.endernodetracker.chat.one and .multi; OBSERVED */
    static final TextPattern FOUND = TextPattern.anchored("chat.combat.ender_node", "ENDER NODE!",
            "(?:\\p{Co} *)?ENDER NODE! You found (?:(?<amount>\\d{1,18}|\\d{1,3}(?:,\\d{3}){1,5})x )?"
                    + "(?<item>.{1,80}?)!",
            "ENDER NODE! You found Enchanted Obsidian!",
            "ENDER NODE! You found 5x Enchanted Ender Pearl!",
            "ENDER NODE! You found Endermite Nest!");

    static final List<TextPattern> ALL = List.of(FOUND);

    private EnderNodePatterns() {}
}
