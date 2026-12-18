package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class HivePatterns {
    /** Source: SkyHanni HoneyhiveReminder.kt (hive-looted); OBSERVED */
    static final TextPattern LOOT = TextPattern.anchored("chat.foraging.honeyhive_looted", "honeyhive",
            "You stick your hand into the honeyhive and feel around\\.\\.\\.",
            "You stick your hand into the honeyhive and feel around...");
    /** Source: SkyHanni HoneyhiveReminder.kt (queen-bee); OBSERVED */
    static final TextPattern QUEEN = TextPattern.anchored("chat.foraging.queen_bee", "QUEEN BEE!",
            "QUEEN BEE! The Honeyhive instantly refilled with loot!",
            "QUEEN BEE! The Honeyhive instantly refilled with loot!");
    /** Source: Skyblocker BeekeeperFilter.java, SkyHanni HotfApi.kt and HotxPatterns.kt; OBSERVED */
    static final TextPattern BUFF = TextPattern.anchored("chat.foraging.beekeeper_buff", "New buff: ",
            "New buff: (?<perk>.*(?:Honeyhives?|Honeycomb|Critters?|Trees lathered).*)\\.",
            "New buff: Honeyhives refill 20% faster.",
            "New buff: Gain 2x Honeycomb from Honeyhives and Trees lathered with Honeycomb.",
            "New buff: Trees lathered with Honeycomb attract Critters 20% faster.",
            "New buff: Trees lathered with Honeycomb have a 25% chance to attract a second Critter.");
    /** Source: SkyHanni HotfApi.kt (HONEYHIVE_REFILL); OBSERVED */
    static final TextPattern REFILL = TextPattern.of("chat.foraging.beekeeper_refill",
            "Honeyhives refill (?<percent>\\d{1,2})% faster", "Honeyhives refill 20% faster");
    /** Source: Skyblocker BeekeeperFilter.java; OBSERVED */
    static final TextPattern DAY = TextPattern.anchored("chat.foraging.beekeeper_new_day", "Beekeeper",
            "New day! Your Beekeeper buff changed!", "New day! Your Beekeeper buff changed!");

    static final List<TextPattern> ALL = List.of(LOOT, QUEEN, BUFF, REFILL, DAY);
}
