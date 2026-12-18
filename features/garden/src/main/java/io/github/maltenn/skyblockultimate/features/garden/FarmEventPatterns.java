package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class FarmEventPatterns {
    /** Source: SkyHanni CropFeverTracker.kt (60 observed, seconds generalized here); OBSERVED */
    static final TextPattern START = TextPattern.anchored("chat.garden.fever_start", "CROP FEVER for",
            "WOAH! You caught a case of the CROP FEVER for (?<seconds>[0-9]{1,3}) seconds!",
            "WOAH! You caught a case of the CROP FEVER for 60 seconds!");

    /** Source: SkyHanni CropFeverTracker.kt; OBSERVED */
    static final TextPattern END = TextPattern.anchored("chat.garden.fever_end", "CROP FEVER",
            "GONE! Your CROP FEVER has been cured!", "GONE! Your CROP FEVER has been cured!");

    /** Source: SkyHanni CropFeverTracker.kt and RngDropEnum.kt (last two examples name only); OBSERVED */
    static final TextPattern DROP = TextPattern.anchored("chat.garden.fever_drop", "DROP! You dropped ",
            "(?<tier>UNCOMMON|RARE|CRAZY RARE|PRAY TO RNGESUS) DROP! You dropped "
                    + "(?<amount>[0-9]{1,6}|[0-9]{1,3},[0-9]{3})x (?<item>.+?)!",
            "RARE DROP! You dropped 48x Enchanted Melon Slice!",
            "UNCOMMON DROP! You dropped 24x Enchanted Melon Slice!",
            "CRAZY RARE DROP! You dropped 48x Enchanted Melon Slice!",
            "PRAY TO RNGESUS DROP! You dropped 48x Enchanted Melon Slice!");

    /** Source: SkyHanni HarvestFeastManager.kt; OBSERVED */
    static final TextPattern MAIN = TextPattern.of("menu.garden.feast", "(?:Harvest|Grand) Feast",
            "Harvest Feast", "Grand Feast");

    /** Source: SkyHanni HarvestFeastManager.kt; OBSERVED */
    static final TextPattern ALL = TextPattern.of("menu.garden.feast_all", "All Crops", "All Crops");

    /** Source: SkyHanni HarvestFeastManager.kt; OBSERVED */
    static final TextPattern OUT = TextPattern.of("menu.garden.feast_out",
            "Out of season until the next Feast!", "Out of season until the next Feast!");

    /** Source: SkyHanni HarvestFeastManager.kt; OBSERVED */
    static final TextPattern IN = TextPattern.of("menu.garden.feast_in", "Will be in-season in (?<time>.+)!",
            "Will be in-season in 20h!", "Will be in-season in 13m!");

    private FarmEventPatterns() {}
}
