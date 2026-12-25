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

    /**
     * The High Class Archfiend Helmet doubles or deletes a mob drop, one line after the drop. The amount
     * is the one before. Source: Feesh RareDropsPublisher.kt and SBO ArchfiendHelmet.kt; OBSERVED.
     */
    static final TextPattern GAMBLE = TextPattern.anchored("chat.diana.helmet_gamble", "! You",
            "(?:JACKPOT|WOMP WOMP)! You(?:r High Class Archfiend Helmet)? just (?<result>DOUBLED|DELETED)"
                    + " (?:an? )?(?<item>.+?)(?: x(?<count>[\\d,]+))?!",
            "JACKPOT! You just DOUBLED a Chimera!", "JACKPOT! You just DOUBLED a Enchanted Raw Cod x8!",
            "WOMP WOMP! You just DELETED a Prismarine Crystals x32!",
            "WOMP WOMP! You just DELETED a Enchanted Book (Flash I)!");

    /** The same for a dye, right after its broadcast. Source: Feesh RareDropsPublisher.kt; OBSERVED. */
    static final TextPattern DYE_GAMBLE = TextPattern.anchored("chat.diana.helmet_dye", "Archfiend Helmet",
            "(?:Miraculously|Tragically), this item was (?<result>DOUBLED|DELETED) by their High Class Archfiend Helmet!.*",
            "Miraculously, this item was DOUBLED by their High Class Archfiend Helmet!",
            "Tragically, this item was DELETED by their High Class Archfiend Helmet!");
}
