package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class CooldownPatterns {
    private static final String SECONDS = "(?<seconds>\\d{1,8}(?:\\.\\d+)?)s";
    /** Source: Skyblocker AbilityFilter.java; OBSERVED */
    static final TextPattern ON_COOLDOWN = TextPattern.anchored("cooldowns.on_cooldown", "on cooldown for",
            "This ability is on cooldown for " + SECONDS + "\\.", "This ability is on cooldown for 4s.",
            "This ability is on cooldown for 42s.");
    /** Source: Skyblocker AbilityFilter.java; OBSERVED */
    static final TextPattern CHARGE = TextPattern.anchored("cooldowns.charge", "No more charges",
            "No more charges, next one in " + SECONDS + "!", "No more charges, next one in 0.5s!",
            "No more charges, next one in 13.2s!");

    private CooldownPatterns() {}
}
