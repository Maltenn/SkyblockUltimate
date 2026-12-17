package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class CooldownPatterns {
    private static final String SECONDS = "(?<seconds>\\d{1,8}(?:\\.\\d+)?)s";
    /** Source: Skyblocker ItemAbility.java; OBSERVED */
    static final TextPattern ABILITY = TextPattern.of("cooldowns.lore_ability",
            "(?:⦾ +)?(?:Item )?Ability: +(?<name>.+?)(?: +(?<activation>(?:SNEAK )?(?:RIGHT CLICK|LEFT CLICK|SHIFT|SNEAK)))?",
            "Ability: Instant Transmission  RIGHT CLICK", "⦾ Item Ability: Ether Transmission  SNEAK RIGHT CLICK");
    /** Source: Skyblocker ItemAbility.java; OBSERVED */
    static final TextPattern COOLDOWN = TextPattern.of("cooldowns.lore_cooldown", "Cooldown: +" + SECONDS,
            "Cooldown: 3s", "Cooldown: 0.5s");
    /** Source: Skyblocker ItemAbility.java; OBSERVED */
    static final TextPattern MANA = TextPattern.of("cooldowns.lore_mana", "Mana Cost: +(?<mana>\\d{1,12}(?:,\\d{3}){0,2})",
            "Mana Cost: 50", "Mana Cost: 1,200");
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
