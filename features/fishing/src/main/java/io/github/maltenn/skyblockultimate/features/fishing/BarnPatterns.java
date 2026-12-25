package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class BarnPatterns {
    private BarnPatterns() {}

    /** Source: Feesh BarnFishingTimer.kt; OBSERVED */
    static final TextPattern CAP = TextPattern.anchored("chat.fishing.creature_cap", "another Sea Creature",
            "\\s*There is not enough space for another Sea Creature!.*",
            "There is not enough space for another Sea Creature! Kill some to make space for new ones!");
}
