package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class GreenhousePatterns {
    private GreenhousePatterns() {}

    /** Source: SkyHanni GreenhouseUtils.kt (garden.greenhouse.growthcycle.inventory); OBSERVED */
    static final TextPattern MENU = TextPattern.of("menu.garden.crop_diagnostics",
            "Crop Diagnostics", "Crop Diagnostics");

    /** Source: SkyHanni GrowthCycle.kt (garden.greenhouse.growthcycle.nextstage); OBSERVED */
    static final TextPattern NEXT_STAGE = TextPattern.of("lore.garden.greenhouse_next_stage",
            "Next Stage: (?<time>(?:\\d{1,2}h)?(?: ?\\d{1,2}m)?(?: ?\\d{1,2}s)?)",
            "Next Stage: 1h 40m 20s", "Next Stage: 40m 20s", "Next Stage: 20m 1s", "Next Stage: 20s");

    /** Source: SkyHanni HarvestableHighlight.kt (Harvestable); OBSERVED */
    static final TextPattern STATUS = TextPattern.of("lore.garden.greenhouse_status",
            "Status: (?<status>[A-Z][A-Za-z ]{0,30})", "Status: Harvestable");

    /**
     * Source: SkyHanni HarvestableHighlight.kt (line prefixes "Drops: " and "Rewards: "); OBSERVED.
     * The text after the colon has no reference example, and cleaned lore loses trailing spaces.
     */
    static final TextPattern DROPS = TextPattern.of("lore.garden.greenhouse_drops",
            "(?<kind>Drops|Rewards):(?: .*)?", "Drops: ", "Rewards: ", "Drops:", "Rewards:");

    /** Source: SkyHanni HarvestableHighlight.kt (water); OBSERVED */
    static final TextPattern WATER_OK = TextPattern.of("lore.garden.greenhouse_water_ok",
            "This crop has enough water to|This crop doesn't need water!",
            "This crop has enough water to", "This crop doesn't need water!");
}
