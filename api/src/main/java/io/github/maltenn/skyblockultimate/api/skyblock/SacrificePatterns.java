package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Only the altar owner's messages. Chat keeps item decorations and resource-pack glyphs. */
@Experimental
public final class SacrificePatterns {
    private SacrificePatterns() {}

    private static final String NUMBER = "(?<amount>[1-9][0-9]{0,8}(?:,[0-9]{3}){0,3})";

    /** Source: SkyHanni DraconicSacrificeTracker.kt; OBSERVED */
    public static final TextPattern OWN = TextPattern.anchored("chat.combat.sacrifice", "SACRIFICE!",
            "^SACRIFICE! You turned (?<item>.+) into " + NUMBER + " Dragon Essence!$",
            "SACRIFICE! You turned Ender Boots into 3 Dragon Essence!",
            "SACRIFICE! You turned Ender Helmet into 3 Dragon Essence!",
            "SACRIFICE! You turned Old Dragon Helmet into 25 Dragon Essence!",
            "SACRIFICE! You turned Wise Dragon Helmet into 25 Dragon Essence!");

    /** Source: SkyHanni DraconicSacrificeTracker.kt, ChatFilter.kt; OBSERVED */
    public static final TextPattern BONUS = TextPattern.anchored("chat.combat.sacrifice_bonus", "BONUS LOOT!",
            "^BONUS LOOT! You also received (?:" + NUMBER + "x )?(?<item>.+) from your sacrifice!$",
            "BONUS LOOT! You also received 17x Wise Dragon Fragment from your sacrifice!",
            "BONUS LOOT! You also received Ritual Residue from your sacrifice!");
}
