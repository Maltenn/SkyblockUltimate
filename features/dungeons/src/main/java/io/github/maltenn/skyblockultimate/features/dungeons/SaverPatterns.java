package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class SaverPatterns {
    private SaverPatterns() {}

    // Accept decoration before the item name, but never a sender or a channel.
    private static final String START = "(?i)^\\s*(?!(?:party|guild|co-op)\\s*>|(?:from|to)\\b|\\[boss])";
    private static final String MASK = "(?:your\\s+)?[\\p{So}\\p{Co}*✪⚚]*\\s*";
    private static final String SAVE = "\\s+mask\\b.*?\\bsaved your life\\b.*";

    /** Source: SkyHanni HighlightBonzoMasks.kt, Odin InvincibilityTimer.kt (starred "Your ⚚ Bonzo's"); OBSERVED */
    static final TextPattern BONZO = TextPattern.of("chat.saver.bonzo",
            START + MASK + "bonzo(?:['’]s)?" + SAVE,
            "Your Bonzo's Mask saved your life!", "Your ⚚ Bonzo's Mask saved your life!");
    /** Source: SkyHanni HighlightBonzoMasks.kt, Odin InvincibilityTimer.kt; OBSERVED */
    static final TextPattern SPIRIT = TextPattern.of("chat.saver.spirit",
            START + "(?:second wind(?: activated)?\\s*[!:.-]+\\s*)?" + MASK + "spirit" + SAVE,
            "Second Wind Activated! Your Spirit Mask saved your life!");
    /** Source: Odin InvincibilityTimer.kt; OBSERVED */
    static final TextPattern PHOENIX = TextPattern.of("chat.saver.phoenix",
            START + "(?:rekindle\\s*[!:.-]+\\s*)?(?:your )?phoenix pet\\b.*?\\bsaved you\\b.*",
            "Your Phoenix Pet saved you from certain death!");
    /** Source: SkyOcean InvulnerabilityAnimation.kt; OBSERVED */
    static final TextPattern REMNANT = TextPattern.of("chat.saver.remnant",
            START + "(?:your )?remnant of the eye saved you from certain death!\\s*$",
            "Your Remnant of the Eye saved you from certain death!");
    /** Source: Odin InvincibilityTimer.kt (mask lore line); OBSERVED */
    static final TextPattern COOLDOWN = TextPattern.of("lore.saver.cooldown",
            START + "(?:\\p{So}\\s*)?cooldown:\\s*(?<seconds>[0-9]{1,6})\\s*s(?:ec(?:ond)?s?)?\\b.*",
            "Cooldown: 360s", "Cooldown: 30s");
}
