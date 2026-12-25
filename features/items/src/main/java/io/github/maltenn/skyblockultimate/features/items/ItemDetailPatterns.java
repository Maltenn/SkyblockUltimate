package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Live examples come from the 2026-12-14 and 2026-12-17 recordings. */
final class ItemDetailPatterns {
    private ItemDetailPatterns() {}

    private static final String COUNT = "(?:[0-9]{1,3}(?:,[0-9]{3}){1,6}|[0-9]{1,19})";

    /** Source: SBU raw recordings (not committed), SkyOcean DrillLoreModifier.kt; VERIFIED */
    static final TextPattern TANK = TextPattern.anchored("item.details.tank", "Fuel Tank",
            "(?<missing>Fuel Tank: Not Installed)|[A-Za-z'-]+(?: [A-Za-z'-]+)* Fuel Tank",
            "Fuel Tank: Not Installed", "Mithril-Infused Fuel Tank", "Gemstone Fuel Tank", "Perfectly-Cut Fuel Tank");
    /** Source: SBU raw recordings (not committed); VERIFIED */
    static final TextPattern TANK_SIZE = TextPattern.anchored("item.details.tank_size", "Max Fuel Capacity",
            "(?<size>" + COUNT + ") Max Fuel Capacity", "10,000 Max Fuel Capacity", "100,000 Max Fuel Capacity");
    /** Source: SBU raw recordings (not committed); VERIFIED */
    static final TextPattern TANK_COOLDOWN = TextPattern.anchored("item.details.tank_cooldown", "Pickaxe Ability Cooldown",
            "(?<cooldown>-[0-9]{1,2}%) Pickaxe Ability Cooldown", "-2% Pickaxe Ability Cooldown", "-10% Pickaxe Ability Cooldown");
    /** Source: SBU raw recordings (not committed), SkyOcean DrillLoreModifier.kt; VERIFIED */
    static final TextPattern ENGINE = TextPattern.anchored("item.details.engine", "Drill Engine",
            "(?<missing>Drill Engine: Not Installed)|[A-Za-z'-]+(?: [A-Za-z'-]+)* Drill Engine",
            "Drill Engine: Not Installed", "Titanium Drill Engine", "Amber-Polished Drill Engine");
    /** Source: SBU raw recordings (not committed); VERIFIED */
    static final TextPattern ENGINE_STAT = TextPattern.anchored("item.details.engine_stat", " Mining ",
            "(?<stat>[+]" + COUNT + "[^0-9,\\s]?) Mining (?:Speed|Fortune)",
            "+600\ue015 Mining Speed", "+100\ue053 Mining Fortune");
    /** Source: SBU raw recordings (not committed); VERIFIED */
    static final TextPattern MODULE_NONE = TextPattern.anchored("item.details.module_none", "Upgrade Module",
            "Upgrade Module: Not Installed", "Upgrade Module: Not Installed");
    /** Source: SBU raw recordings (not committed); VERIFIED */
    static final TextPattern PART_HINT = TextPattern.anchored("item.details.part_hint", "Apply Drill Parts",
            "Apply Drill Parts to this Drill by", "Apply Drill Parts to this Drill by");
    /** Source: SBU raw recordings (not committed), SkyOcean PetCandy.kt; VERIFIED */
    static final TextPattern PET_CANDY = TextPattern.anchored("item.details.pet_candy", ") Pet Candy Used",
            ".*[)] Pet Candy Used", "(6/10) Pet Candy Used", "(10/10) Pet Candy Used");
    /** Source: SBU raw recordings (not committed), SkyOcean PetCandy.kt; VERIFIED */
    static final TextPattern PET_MAX = TextPattern.anchored("item.details.pet_max", "MAX LEVEL", "MAX LEVEL", "MAX LEVEL");
    /** Source: Skysoft data/item_list/items.json PREHISTORIC_EGG; OBSERVED */
    static final TextPattern EGG_STEP = TextPattern.anchored("item.details.egg_step", " Armadillo!",
            "(?<blocks>" + COUNT + "): (?<chance>100|[1-9][0-9]?)% for an? (?<tier>[A-Za-z]+) Armadillo!",
            "4,000: 50% for a Common Armadillo!", "10,000: 50% for an Uncommon Armadillo!",
            "100,000: 100% for a Legendary Armadillo!");
    /** Source: SkyOcean MidasPaidBreakdownModifier.kt; OBSERVED for the label, UNVERIFIED for the coins behind it (no reference) */
    static final TextPattern MIDAS_PAID = TextPattern.anchored("item.details.midas_paid", "Price paid: ",
            ".*?Price paid: (?:(?<coins>" + COUNT + ")(?![0-9,.a-zA-Z]))?.*", "Price paid: ");

    static long count(String digits) {
        if (digits == null) return -1;
        try {
            return Long.parseLong(digits.replace(",", ""));
        } catch (NumberFormatException invalid) {
            return -1;
        }
    }
}
