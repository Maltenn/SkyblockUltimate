package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Shared by the effects reader, Slayer warnings and the domain pattern catalogue. */
@Experimental
public final class GummyPatterns {
    private GummyPatterns() {}

    /** Source: SkyHanni NonGodPotEffect.kt; OBSERVED */
    public static final TextPattern GUMMY = TextPattern.anchored("effects.gummy", "Gummy Polar Bear",
            "You ate a Re-[hH]eated Gummy Polar Bear!", "You ate a Re-heated Gummy Polar Bear!");
    /** Source: live recording 2026-12-17 (Slayer weapon lore), Skysoft item_list/items.json; OBSERVED */
    public static final TextPattern WEAPON = TextPattern.of("item.combat.slayer_weapon",
            "(?:Gain |Grants )?\\+[0-9,]+☯ Combat Wisdom (?:against|towards)\\b.*",
            "Gain +45☯ Combat Wisdom against", "+45☯ Combat Wisdom against",
            "Grants +55☯ Combat Wisdom towards", "Gain +30☯ Combat Wisdom against ");
}
