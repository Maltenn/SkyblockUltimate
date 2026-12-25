package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class RagnarockPatterns {
    private static final String NUMBER = "(\\d+(?:,\\d{3})*(?:\\.\\d+)?)";
    /** Source: SkyHanni ColorfulItemStats.kt; OBSERVED */
    static final TextPattern STAT = TextPattern.of("item.combat.ragnarock_stat",
            "(?i)^\\s*Strength:\\s*([+-]?)" + NUMBER + ".*", "Strength: +150", "Strength: +60 (+20) (+40) (+199.2)");
    // Lore lines end in the activation ("  RIGHT CLICK"); the trailing .* keeps it out of the read block.
    /** Source: Skyblocker ItemAbility.java (ABILITY_NAME_PATTERN), lore in Skyblocker ItemUtilsTest.java; OBSERVED */
    static final TextPattern HEADER = TextPattern.of("item.combat.ragnarock_header",
            "(?i)(?:⦾ )?\\bAbility\\s*:\\s*(?:(?<axe>ragnaroc?k)\\b|\\w+).*", "Ability: Ragnarok", "Ability: Ragnarock",
            "Ability: Ragnarok  RIGHT CLICK", "Ability: Wither Impact  RIGHT CLICK",
            "Ability: Mining Speed Boost  RIGHT CLICK");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern GAIN = TextPattern.of("item.combat.ragnarock_gain",
            "(?i)(\\+?)" + NUMBER + "\\s*(%?)[^\\d%.!?]{0,80}\\bStrength\\b",
            "+100 Strength", "50% of this weapon's Strength");

    /** Source: no reference; UNVERIFIED */
    static final TextPattern ABILITY = TextPattern.of("action.combat.ragnarock",
            "(?i)ragnaroc?k", "Ragnarok", "Ragnarock");

    private RagnarockPatterns() {}

    /** Source: SkyHanni ItemAbilityCooldown.kt (chat), Odin Ragnarock.kt (cancelRegex); OBSERVED */
    static final TextPattern CANCELLED = TextPattern.of("chat.combat.ragnarock_cancelled",
            "(?i)(?=[^:]*\\bragnaroc?k\\b)[^:]*\\bcancel(?:s|led|ed|ling|ing|lation)?\\b.*",
            "Ragnarock was cancelled due to being hit!", "Ragnarock was cancelled due to taking damage!");
}
