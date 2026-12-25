package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class ChipPatterns {
    private ChipPatterns() {}

    /** Source: Skyblocker ChipLevelAdder.java (title), same as menu.slot_label.chip_menu; OBSERVED */
    static final TextPattern MENU = TextPattern.anchored("menu.garden.chips", "Manage Chips",
            "(?:\\([0-9]+/[0-9]+\\) )?Manage Chips", "Manage Chips", "(1/2) Manage Chips");
    /** Source: Skyblocker ChipLevelAdder.java (first lore line, the maximum is optional); OBSERVED */
    static final TextPattern LEVEL = TextPattern.anchored("lore.garden.chip_level", "Level ",
            "Level (?<level>[0-9]{1,2})(?:/(?<max>[0-9]{1,2})?)?", "Level 5/10", "Level 20/20", "Level 3");
    /** Source: SkyBlockZH Garden_Runtime.json (captured in game, Epic only; Legendary is a guess); OBSERVED */
    static final TextPattern COPIES = TextPattern.anchored("lore.garden.chip_copies", "to upgrade this chip to",
            "Redeem (?<count>[0-9]{1,2}) more .+ Chips? to upgrade this chip to (?<rarity>[A-Z]+)!",
            "Redeem 4 more Cropshot Chips to upgrade this chip to EPIC!",
            "Redeem 1 more Sowledge Chip to upgrade this chip to LEGENDARY!");
    /**
     * Source: SkyBlockZH Garden_Runtime.json ("100,000 Sowdust") and SkyHanni 9.8.0 (" - 250,000,000 Sowdust" in the
     * same menu); that this is how the next level of a chip is priced is UNVERIFIED
     */
    static final TextPattern PRICE = TextPattern.anchored("lore.garden.chip_price", "Sowdust",
            "(?:- )?(?<amount>[0-9]{1,3}(?:,[0-9]{3})*) Sowdust",
            "100,000 Sowdust", "- 250,000,000 Sowdust");
}
