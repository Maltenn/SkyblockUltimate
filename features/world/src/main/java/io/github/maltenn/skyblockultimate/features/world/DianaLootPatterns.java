package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class DianaLootPatterns {
    private DianaLootPatterns() {}

    /** Source: SkyHanni DianaProfitTracker.kt diana.chat.coins.colorless; OBSERVED. */
    static final TextPattern COINS = TextPattern.anchored("chat.diana.coins_dug", "coins",
            "Wow! You dug out (?<coins>[\\d,.]+) coins!",
            "Wow! You dug out 1,000 coins!", "Wow! You dug out 120,000 coins!", "Wow! You dug out 750 coins!");

    /**
     * Source: SBO Tracker.kt; OBSERVED. The rank tags and the number behind the dye: SBO ArchfiendHelmet.kt and the
     * examples of Skyblocker DyeSpecialEffects.java for other dyes.
     */
    static final TextPattern DYE = TextPattern.anchored("chat.diana.dye_found", "Mythological Dye",
            "[A-Z ]*WOW! (?:\\[[^\\]]+\\] )*(?<player>\\w{1,16}) \\w+ a Mythological Dye.*",
            "WOW! [MVP+] Name found a Mythological Dye!", "WOW! [MVP+] Name found a Mythological Dye #7!",
            "WOW! Name dropped a Mythological Dye!");

    /** Source: SBO Tracker.kt, which allows any words around "You just dug out" and the name; OBSERVED, whole line unknown. */
    static final TextPattern FISH = TextPattern.anchored("chat.diana.myth_fish", "Myth the Fish",
            "[^:]*?You just dug out [^:]*?Myth the Fish\\b[^:]*",
            "WOW! You just dug out Myth the Fish!", "Wow! You just dug out a Myth the Fish!");
}
