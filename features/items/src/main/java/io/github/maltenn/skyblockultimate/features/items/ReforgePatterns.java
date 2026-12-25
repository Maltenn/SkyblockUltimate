package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ReforgePatterns {
    private ReforgePatterns() {}

    /** Source: SkyHanni ReforgeHelper.kt reforge.menu.blacksmith; OBSERVED */
    static final TextPattern BLACKSMITH = TextPattern.of("menu.reforge.blacksmith", "Reforge Item", "Reforge Item");
    /** Source: SkyHanni ReforgeHelper.kt reforge.menu.hex; OBSERVED */
    static final TextPattern HEX = TextPattern.of("menu.reforge.hex", "The Hex ➜ Reforges", "The Hex ➜ Reforges");
    /** Source: SkyHanni ReforgeHelper.kt reforge.lore.click-to-reforge; OBSERVED */
    static final TextPattern CLICK = TextPattern.of("lore.reforge.click", "Click to reforge!", "Click to reforge!");
    /** Source: SkyHanni ReforgeHelper.kt reforge.chat.success.colorless; OBSERVED */
    static final TextPattern ROLLED = TextPattern.of("chat.reforge.rolled",
            "You reforged your (?<from>.+) into an? (?<to>.+)!",
            "You reforged your Gentle Dreadlord Sword into a Heroic Dreadlord Sword!");
    /** Source: SkyHanni ReforgeHelper.kt reforge.chat.success.colorless; OBSERVED */
    static final TextPattern APPLIED = TextPattern.of("chat.reforge.applied",
            "You applied an? (?<what>.+) to your (?<item>.+)!",
            "You applied a Recombobulator 3000 to your Heroic Dreadlord Sword!");
    /** Source: SkyHanni ReforgeHelper.kt reforge.chat.fail.colorless; OBSERVED */
    static final TextPattern WAIT = TextPattern.of("chat.reforge.wait",
            "Wait a moment before reforging again!|Whoa! Slow down there!",
            "Wait a moment before reforging again!", "Whoa! Slow down there!");
    /** Source: SkyHanni ItemUtilsTest.kt and Skyblocker ItemUtilsTest.java; OBSERVED */
    static final TextPattern CAN_REFORGE = TextPattern.of("lore.reforge.can_reforge",
            "This item can be reforged!", "This item can be reforged!");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern COST = TextPattern.of("lore.reforge.cost",
            "(?<coins>[0-9][0-9,]*) Coins", "500 Coins", "5,000 Coins", "1,000,000 Coins");

    static final List<TextPattern> ALL = List.of(BLACKSMITH, HEX, CLICK, ROLLED, APPLIED, WAIT, CAN_REFORGE, COST);
}
