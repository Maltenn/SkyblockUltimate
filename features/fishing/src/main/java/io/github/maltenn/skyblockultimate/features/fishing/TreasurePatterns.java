package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.skyblock.DyePatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class TreasurePatterns {
    private TreasurePatterns() {}

    /** Source: SkyHanni FishingProfitTracker.kt (fishing.tracker.chat.coins.colorless),
     * RareDropMessages.kt (fishedmessage, names OUTSTANDING), AttributeShardsData.kt
     * (caught-multiple.shards), ChatFilter.kt; Feesh TreasureCatchPublisher.kt, ShardsCaughtPublisher.kt,
     * FishingProfitTracker.kt (the leading glyph is any one character, also the non-private ⛃, and the
     * x-suffix may carry commas); OBSERVED. The squid OUTSTANDING example is ours. */
    public static final TextPattern TREASURE = TextPattern.anchored("chat.fishing.treasure", "CATCH!",
            "^(?:\\S )?(?<grade>GOOD|GREAT|OUTSTANDING) CATCH! (?:You (?:caught|found) )?"
                    + "(?:an? ){0,2}(?:(?<count>\\d[\\d,]{0,12})x? )?(?:\\[Lvl 1] )?"
                    + "(?<item>[^!.:()]{1,80}?)(?: x(?<suffix>\\d[\\d,]{0,12}))?[!.]?$",
            "\uE025 GOOD CATCH! You caught 36,064 Coins!",
            "\uE025 GREAT CATCH! You caught 133,431 Coins!",
            "\uE025 GREAT CATCH! You caught a [Lvl 1] Squid!",
            "OUTSTANDING CATCH! You caught a [Lvl 1] Squid!",
            "\uE025 GOOD CATCH! You caught Water Snake Shard x3!",
            "\uE025 GREAT CATCH! You caught Giant Water Bug Shard x3!",
            "\uE025 GOOD CATCH! You caught a Water Snake Shard!",
            "\uE025 GOOD CATCH! You caught an a Shinyfish Shard!",
            "GOOD CATCH! You found a Fish Bait.", "GOOD CATCH! You found a Grand Experience Bottle.",
            "GOOD CATCH! You found a Blessed Bait.", "GOOD CATCH! You found a Dark Bait.",
            "GOOD CATCH! You found a Light Bait.", "GOOD CATCH! You found a Hot Bait.",
            "GOOD CATCH! You found a Spooky Bait.", "GOOD CATCH! You caught 4x Enchanted Raw Fish!",
            "GREAT CATCH! Deep Sea Orb!",
            "\u26C3 GOOD CATCH! You caught a Shinyfish Shard!",
            "\u26C3 GOOD CATCH! You caught an Abyssal Lanternfish Shard!",
            "\uE025 GOOD CATCH! You caught Solar Shard!",
            "\uE025 OUTSTANDING CATCH! You caught a Giant Water Bug Shard x7!",
            "\uE025 GOOD CATCH! You caught an Ember Shard x2!",
            "\uE025 GOOD CATCH! You caught a 47,385 Coins!",
            "\uE025 GREAT CATCH! You caught an Ice Essence x56!");

    /** Shared with the drop history, which also reads the lootshared line. */
    public static final TextPattern DYE = DyePatterns.FOUND;

    public static final List<TextPattern> ALL = List.of(TREASURE, DYE);
}
