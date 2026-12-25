package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Fishing rewards shared by the pattern catalogue and the panel. */
@Experimental
public final class FishingPatterns {
    private FishingPatterns() {
    }

    /** Feesh ChumBucketAutoPickupAlert.kt, OBSERVED. */
    public static final TextPattern CHUM = TextPattern.anchored("chat.fishing.chum_returned",
            "Automatically picked up the Chum Bucket",
            "Automatically picked up the (?<bucket>Chum Bucket) you left back there!",
            "Automatically picked up the Chum Bucket you left back there!");
    /** UNVERIFIED until a Chumcap pickup is recorded. */
    public static final TextPattern CHUMCAP = TextPattern.anchored("chat.fishing.chumcap_returned",
            "Automatically picked up the Chumcap Bucket",
            "Automatically picked up the (?<bucket>Chumcap Bucket) you left back there!",
            "Automatically picked up the Chumcap Bucket you left back there!");

    /** Feesh ConsumablesPublishers.kt, OBSERVED. The Fishing Wisdom icon can be any glyph. */
    public static final TextPattern MOBY = TextPattern.anchored("chat.fishing.moby_consumed",
            "You consumed a Moby-Duck",
            "You consumed a Moby-Duck: Collector's Edition and gained \\+\\d+\\S? Fishing Wisdom for \\d+m!",
            "You consumed a Moby-Duck: Collector's Edition and gained +30\u262F Fishing Wisdom for 60m!");

    /**
     * Treasure catches start with an icon (a private-use glyph, or ⛃ and ♪ in Feesh's captures);
     * junk and music catches use the same shape.
     * Source: SkyHanni FishingProfitTracker.kt, RareDropMessages.kt, ChatFilter.kt, AttributeShardsData.kt,
     * Feesh ShardsCaughtPublisher.kt, TreasureCatchPublisher.kt; OBSERVED
     */
    public static final TextPattern CATCH = TextPattern.of("chat.fishing.loot",
            "(?:[\\p{Co}\\p{So}] )?(?:(?:(?:GOOD|GREAT|OUTSTANDING)(?: JUNK)?|MUSICAL) CATCH! (?:You (?:caught|found) )?"
                    + "|You caught )"
                    + "(?:an? ){0,2}(?:x?(?<count>[0-9][0-9,]{0,12})x? )?(?:\\[Lvl 1] )?"
                    + "(?<item>[^!.:]{1,80}?)(?: x(?<suffix>[0-9]{1,9}))?[!.]?",
            "You caught a Raw Fish!", "GOOD CATCH! You caught 4x Enchanted Raw Fish!",
            "\uE025 GOOD CATCH! You caught 36,064 Coins!", "\uE025 GREAT CATCH! You caught 133,431 Coins!",
            "GREAT CATCH! Deep Sea Orb!", "\uE025 GREAT CATCH! You caught a [Lvl 1] Squid!",
            "GOOD CATCH! You found a Fish Bait.", "GOOD CATCH! You found a Grand Experience Bottle.",
            "GOOD CATCH! You found a Blessed Bait.", "GOOD CATCH! You found a Dark Bait.",
            "GOOD CATCH! You found a Light Bait.", "GOOD CATCH! You found a Hot Bait.",
            "GOOD CATCH! You found a Spooky Bait.", "\uE025 GOOD CATCH! You caught Water Snake Shard x3!",
            "\uE025 GREAT CATCH! You caught Giant Water Bug Shard x3!",
            "\uE025 GOOD CATCH! You caught a Water Snake Shard!", "OUTSTANDING CATCH! You caught a [Lvl 1] Squid!",
            "⛃ GOOD CATCH! You caught a Shinyfish Shard!", "GOOD CATCH! You caught an a Shinyfish Shard!",
            "⛃ GOOD CATCH! You caught an Abyssal Lanternfish Shard!",
            "\uE025 GOOD CATCH! You caught Solar Shard!", "\uE025 OUTSTANDING CATCH! You caught a Giant Water Bug Shard x7!",
            "\uE025 GOOD CATCH! You caught an Ember Shard x2!", "♪ MUSICAL CATCH! You caught a Music Disc - Cat!",
            "\uE025 GOOD JUNK CATCH! You caught a Rusty Coin!",
            // From a Pocket Black Hole, not a rod.
            "You caught a Sea Archer Shard!", "You caught x4 Carrot King Shards!");
}
