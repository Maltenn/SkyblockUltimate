package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Fishing rewards shared by the pattern catalogue and the panel. */
@Experimental
public final class FishingPatterns {
    private FishingPatterns() {
    }

    /** Source: SkyHanni FishingProfitTracker.kt, RareDropMessages.kt, ChatFilter.kt, AttributeShardsData.kt; OBSERVED */
    public static final TextPattern CATCH = TextPattern.of("chat.fishing.loot",
            "(?:\\p{Co} )?(?:(?:GOOD|GREAT|OUTSTANDING) CATCH! (?:You (?:caught|found) )?|You caught )"
                    + "(?:an? )?(?:(?<count>[0-9][0-9,]{0,12})x? )?(?:\\[Lvl 1] )?"
                    + "(?<item>[^!.:]{1,80}?)(?: x(?<suffix>[0-9]{1,9}))?[!.]?",
            "You caught a Raw Fish!", "GOOD CATCH! You caught 4x Enchanted Raw Fish!",
            "\uE025 GOOD CATCH! You caught 36,064 Coins!", "\uE025 GREAT CATCH! You caught 133,431 Coins!",
            "GREAT CATCH! Deep Sea Orb!", "\uE025 GREAT CATCH! You caught a [Lvl 1] Squid!",
            "GOOD CATCH! You found a Fish Bait.", "GOOD CATCH! You found a Grand Experience Bottle.",
            "GOOD CATCH! You found a Blessed Bait.", "GOOD CATCH! You found a Dark Bait.",
            "GOOD CATCH! You found a Light Bait.", "GOOD CATCH! You found a Hot Bait.",
            "GOOD CATCH! You found a Spooky Bait.", "\uE025 GOOD CATCH! You caught Water Snake Shard x3!",
            "\uE025 GREAT CATCH! You caught Giant Water Bug Shard x3!",
            "\uE025 GOOD CATCH! You caught a Water Snake Shard!", "OUTSTANDING CATCH! You caught a [Lvl 1] Squid!");
}
