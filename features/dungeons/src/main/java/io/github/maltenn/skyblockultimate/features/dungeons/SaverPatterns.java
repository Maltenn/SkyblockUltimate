package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class SaverPatterns {
    private SaverPatterns() {}

    // Accept decoration before the item name, but never a sender or a channel.
    private static final String START = "(?i)^\\s*(?!(?:party|guild|co-op)\\s*>|(?:from|to)\\b|\\[boss])";
    private static final String MASK = "(?:your\\s+)?[\\p{So}*✪⚚]*\\s*";
    private static final String SAVE = "\\s+mask\\b.*?\\bsaved your life\\b.*";

    static final TextPattern BONZO = TextPattern.of("chat.saver.bonzo",
            START + MASK + "bonzo(?:['’]s)?" + SAVE,
            "Your Bonzo's Mask saved your life!", "⚚ Bonzo's Mask just saved your life.");
    static final TextPattern SPIRIT = TextPattern.of("chat.saver.spirit",
            START + "(?:second wind(?: activated)?\\s*[!:.-]+\\s*)?" + MASK + "spirit" + SAVE,
            "Your Spirit Mask saved your life!", "Second Wind! Your ✪ Spirit Mask saved your life!");
    static final TextPattern PHOENIX = TextPattern.of("chat.saver.phoenix",
            START + "(?:rekindle\\s*[!:.-]+\\s*)?(?:your )?phoenix pet\\b.*?\\bsaved you\\b.*",
            "Your Phoenix Pet saved you from certain death!", "Rekindle! Your Phoenix pet has saved you!");
    static final TextPattern COOLDOWN = TextPattern.of("lore.saver.cooldown",
            START + "(?:\\p{So}\\s*)?cooldown:\\s*(?<seconds>[0-9]{1,6})\\s*s(?:ec(?:ond)?s?)?\\b.*",
            "Cooldown: 360s", "⏱ Cooldown: 30 seconds");
}
