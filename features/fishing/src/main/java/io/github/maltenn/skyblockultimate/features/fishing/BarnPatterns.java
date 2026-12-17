package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class BarnPatterns {
    private BarnPatterns() {}

    // Unverified examples pending a recording of the personal limit.
    static final TextPattern CAP = TextPattern.of("chat.fishing.creature_cap",
            "(?i)(?=.*\\bsea\\s+creatures?\\b).*\\b(?:limit|maximum|cap)\\b.*",
            "You have reached your Sea Creature limit!",
            "You already have the maximum number of sea creatures alive!");
}
