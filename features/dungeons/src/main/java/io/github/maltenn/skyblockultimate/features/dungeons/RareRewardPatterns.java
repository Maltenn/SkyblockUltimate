package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class RareRewardPatterns {
    private RareRewardPatterns() {}

    // Allow stripped indentation and tolerate a private-use icon before the announcement.
    private static final String INDENT = "(?: {3,}+)?+";
    private static final String PREFIX = INDENT + "(?:\\p{Co} )?RARE REWARD! ++";
    private static final String ITEM = "(?<item>[^ :][^:]*)";

    /** Source: Skyblocker DungeonsSpecialEffects.java; OBSERVED */
    static final TextPattern OWN = TextPattern.anchored("chat.dungeon.rare_reward_own", "RARE REWARD!",
            PREFIX + "(?!.* found an? )" + ITEM,
            "   RARE REWARD! Recombobulator 3000");

    /** Source: Skyblocker DungeonsSpecialEffects.java; OBSERVED */
    static final TextPattern PLAIN = TextPattern.of("chat.dungeon.chest_reward_line",
            INDENT + "(?!.*(?:DROP!|RARE REWARD!))" + ITEM,
            "   Necron's Handle", "   Shiny Necron's Handle",
            "   Enchanted Book (Giant Killer VII)", "   Master Skull - Tier 5");

    /** Source: SkyHanni ChatFilter.kt; OBSERVED */
    static final TextPattern PARTY = TextPattern.anchored("chat.dungeon.rare_reward_party", "RARE REWARD!",
            PREFIX + "(?:\\[[^\\]:]+] )?(?<player>\\w+) found an? " + ITEM
                    + " in their (?<tier>" + String.join("|", ChestProfitPatterns.TIERS) + ") Chest!",
            "RARE REWARD! Leebys found a Recombobulator 3000 in their Obsidian Chest!");

    static final List<TextPattern> ALL = List.of(OWN, PLAIN, PARTY);
}
