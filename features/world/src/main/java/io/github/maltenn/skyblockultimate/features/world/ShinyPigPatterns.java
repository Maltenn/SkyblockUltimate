package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Year of the Pig chat lines. */
final class ShinyPigPatterns {
    private ShinyPigPatterns() {}

    /** Source: SkyHanni PigFeaturesApi.kt chat.orb.charged.colorless; OBSERVED */
    static final TextPattern CHARGED = TextPattern.anchored("chat.shiny_pig.charged", "The orb is charged!",
            "^SHINY! The orb is charged! Click on it for loot!$",
            "SHINY! The orb is charged! Click on it for loot!");

    /** Source: SkyHanni PigFeaturesApi.kt chat.orb.expired.colorless; OBSERVED */
    static final TextPattern EXPIRED = TextPattern.anchored("chat.shiny_pig.expired", "Your Shiny Orb and associated pig",
            "^Your Shiny Orb and associated pig expired and disappeared\\.$",
            "Your Shiny Orb and associated pig expired and disappeared.");

    /** Source: SkyHanni PigFeaturesApi.kt chat.orb.looted; OBSERVED */
    static final TextPattern LOOTED = TextPattern.anchored("chat.shiny_pig.looted", "SHINY! You received a Shiny Token",
            "^SHINY! You received a Shiny Token(?: and |, )(?<loot>.+) from the Shiny Pig's orb!$",
            "SHINY! You received a Shiny Token and Blood God Crest from the Shiny Pig's orb!",
            "SHINY! You received a Shiny Token and +1,185,000 Coins from the Shiny Pig's orb!",
            "SHINY! You received a Shiny Token and +1,000 Foraging XP from the Shiny Pig's orb!",
            "SHINY! You received a Shiny Token and 16x Enchanted Potato from the Shiny Pig's orb!",
            "SHINY! You received a Shiny Token and +5,000 Combat XP from the Shiny Pig's orb!",
            "SHINY! You received a Shiny Token, +19,500 Coins, and Harvesting VI from the Shiny Pig's orb!");

    /** Source: SkyHanni PigFeaturesApi.kt orb.reward.coins; OBSERVED */
    static final TextPattern COINS = TextPattern.of("chat.shiny_pig.reward_coins",
            "^\\+(?<amount>[0-9][0-9,]*) Coins$", "+3,000 Coins", "+9,721 Coins", "+1,185,000 Coins");

    /** Source: SkyHanni PigFeaturesApi.kt orb.reward.skillxp; OBSERVED */
    static final TextPattern XP = TextPattern.of("chat.shiny_pig.reward_xp",
            "^\\+(?<amount>[0-9][0-9,]*) (?<skill>.+) XP$", "+1,000 Mining XP", "+1,000 Alchemy XP", "+5,000 Combat XP");

    /** Source: SkyHanni PigFeaturesApi.kt chat.orb.looted; OBSERVED */
    static final TextPattern ITEM = TextPattern.of("chat.shiny_pig.reward_item",
            "^(?:(?<count>[0-9][0-9,]*)x )?(?<name>[^+:][^:]*)$", "16x Enchanted Potato", "Harvesting VI", "Blood God Crest");

    static final List<TextPattern> ALL = List.of(CHARGED, EXPIRED, LOOTED, COINS, XP, ITEM);
}
