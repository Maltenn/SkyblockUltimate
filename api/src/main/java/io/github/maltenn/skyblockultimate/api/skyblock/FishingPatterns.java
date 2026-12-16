package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Fishing rewards shared by the pattern catalogue and the panel. */
@Experimental
public final class FishingPatterns {
    private FishingPatterns() {
    }

    // UNVERIFIED until a recording confirms the icon, quantity and punctuation.
    public static final TextPattern CATCH = TextPattern.of("chat.fishing.loot",
            "(?:\\p{Co} )?(?:(?:GOOD|GREAT) CATCH! (?:You caught )?|You caught )"
                    + "(?:an? )?(?:(?<count>[0-9][0-9,]{0,12})x? )?(?<item>[^!.:]{1,80})[!.]?",
            "You caught a Raw Fish!", "GOOD CATCH! You caught 4x Enchanted Raw Fish!",
            "\uE025 GREAT CATCH! You caught 133,431 Coins!", "GREAT CATCH! Deep Sea Orb!");
}
