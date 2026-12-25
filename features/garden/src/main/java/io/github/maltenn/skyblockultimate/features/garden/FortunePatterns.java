package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Menu examples from the 2026-12-14_09-51-05 recording. Tab crop examples follow CropType. */
final class FortunePatterns {
    private FortunePatterns() {}

    private static final String ICON = "[\uE051☘]?";
    private static final String VALUE = "(?<value>[0-9][0-9,]*(?:\\.[0-9]+)?)";
    private static final String NAMES = String.join("|", FortuneRead.CROPS) + "|Melon";
    private static final String CROP_NAME = "(?<crop>" + NAMES + ")";

    /**
     * Source: SBU raw recording 2026-12-14_09-51-05 (not committed),
     * SkyHanni FarmingFortuneDisplay.kt tablist.universal-no-color; VERIFIED
     */
    static final TextPattern TAB = TextPattern.of("tab.garden.fortune",
            "\\s*Farming Fortune:\\s*" + ICON + VALUE,
            " Farming Fortune: \uE051297",
            " Farming Fortune: 1234",
            " Farming Fortune: \uE0511,234",
            " Farming Fortune: \uE0511234");

    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed); VERIFIED */
    static final TextPattern TAB_CHANCE = TextPattern.anchored("tab.garden.bonus_pest_chance", "Bonus Pest Chance:",
            "\\s*Bonus Pest Chance:\\s*\uE019?" + VALUE,
            " Bonus Pest Chance: \uE019118");

    /** Source: SkyHanni FarmingFortuneDisplay.kt tablist.cropspecific-no-color, CropType.kt; OBSERVED */
    static final TextPattern CROP = TextPattern.of("tab.garden.crop_fortune",
            "\\s*" + CROP_NAME + " Fortune:\\s*" + ICON + VALUE,
            " Wheat Fortune: \uE051123",
            " Melon Slice Fortune: 45",
            " Cocoa Beans Fortune: \uE05160",
            " Wild Rose Fortune: 12");

    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed); VERIFIED */
    static final TextPattern STATS = TextPattern.of("menu.garden.farming_stats",
            "Farming Stats",
            "Farming Stats");

    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed); VERIFIED */
    static final TextPattern TOTAL = TextPattern.of("menu.garden.fortune_total",
            "\\s*" + ICON + "\\s*(?<crop>Farming|" + NAMES + ") Fortune " + VALUE,
            " \uE051 Farming Fortune 506.6",
            " \uE051 Wheat Fortune 57.5",
            " \uE051 Melon Slice Fortune 55.55",
            " \uE051 Pumpkin Fortune 30",
            " \uE051 Wild Rose Fortune 47.19",
            "Farming Fortune 506.6");

    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed); VERIFIED */
    static final TextPattern DETAIL = TextPattern.of("menu.garden.fortune_detail",
            "Total Fortune: \\+" + VALUE + ICON,
            "Total Fortune: +57.5\uE051",
            "Total Fortune: +54.76\uE051");

    /**
     * Source: SBU raw recording 2026-12-14_09-51-05 (not committed),
     * Skyblocker GardenUpgradesAdder.java TIER_PATTERN; VERIFIED
     */
    static final TextPattern TIER = TextPattern.anchored("menu.garden.crop_upgrade_tier",
            "Current Tier:", "Current Tier: (?<tier>\\d{1,3})/(?<max>[1-9]\\d{0,2})",
            "Current Tier: 5/9",
            "Current Tier: 7/9",
            "Current Tier: 9/9",
            "Current Tier: 6/9",
            "Current Tier: 10/10",
            "Current Tier: 3/5");

    /**
     * Source: SBU raw recording 2026-12-14_09-51-05 (not committed),
     * SkyHanni CropUpgrades.kt; VERIFIED
     */
    static final TextPattern UPGRADES = TextPattern.of("menu.garden.crop_upgrades",
            "Crop Upgrades",
            "Crop Upgrades");

    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed); VERIFIED */
    static final TextPattern UPGRADE = TextPattern.anchored("menu.garden.crop_upgrade_fortune", " Fortune: +",
            CROP_NAME + " Fortune: \\+" + VALUE + ICON,
            "Wheat Fortune: +25\uE051",
            "Potato Fortune: +35\uE051",
            "Sugar Cane Fortune: +25\uE051",
            "Sunflower Fortune: +30\uE051");

    /**
     * Source: SBU raw recording 2026-12-14_09-51-05 (not committed),
     * SkyHanni AnitaExtraFarmingFortune.kt farmingfortune; VERIFIED
     */
    static final TextPattern ANITA = TextPattern.of("menu.garden.anita_fortune",
            "You have: \\+" + VALUE + ICON + " Farming Fortune",
            "You have: +12\uE051 Farming Fortune",
            "You have: +4 Farming Fortune");

    /**
     * Source: SBU raw recording 2026-12-14_09-51-05 (not committed),
     * SkyHanni AnitaExtraFarmingFortune.kt realamount.new; VERIFIED
     */
    static final TextPattern TICKETS = TextPattern.of("menu.garden.anita_tickets",
            "Jacob's Ticket x(?<count>\\d[\\d,]*)",
            "Jacob's Ticket x100",
            "Jacob's Ticket x450");

    /**
     * Source: SBU raw recording 2026-12-14_09-51-05 (not committed),
     * SkyHanni AnitaExtraFarmingFortune.kt; VERIFIED
     */
    static final TextPattern EXTRA = TextPattern.of("menu.garden.anita_extra",
            "Extra Farming Fortune",
            "Extra Farming Fortune");

    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed); VERIFIED */
    static final TextPattern GAIN = TextPattern.of("menu.garden.anita_gain",
            "Permanently gain \\+" + VALUE + ICON + " Farming",
            "Permanently gain +4\uE051 Farming");

    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed); VERIFIED */
    static final TextPattern BONUS = TextPattern.anchored("menu.garden.bestiary_fortune", " Farming Fortune",
            "\\+" + VALUE + ICON + " Farming Fortune",
            "+57.6\uE051 Farming Fortune",
            "+3\uE051 Farming Fortune");

    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed); VERIFIED */
    static final TextPattern GARDEN = TextPattern.of("menu.garden.bestiary_garden",
            "The Garden",
            "The Garden");

    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed); VERIFIED */
    static final TextPattern HEADER = TextPattern.of("menu.garden.bestiary_bonus",
            "Garden Bonus",
            "Garden Bonus");

    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed); VERIFIED */
    static final TextPattern CHANCE = TextPattern.of("menu.garden.bonus_pest_chance",
            "\\s*\uE019?\\s*Bonus Pest Chance " + VALUE + "%",
            " \uE019 Bonus Pest Chance 118%");

    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed); VERIFIED */
    static final TextPattern INFESTATION = TextPattern.of("menu.garden.infestation",
            "\\s*\uE07F?\\s*(?:\\((?<base>\\d+)-(?<baseTo>\\d+)\\) )?"
                    + "(?:(?<from>\\d+)-)?(?<to>\\d+) Pests (?:SAFE|-(?<cut>\\d+)% ?"+ ICON + ")",
            " \uE07F (0-3) 0-4 Pests SAFE",
            " \uE07F 5 Pests -5% \uE051",
            " \uE07F 6 Pests -15% \uE051",
            " \uE07F 7 Pests -30% \uE051",
            " \uE07F 8 Pests -50% \uE051");

    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed); VERIFIED */
    static final TextPattern BRACKETS = TextPattern.of("menu.garden.unique_brackets",
            "Unique Brackets Reached",
            "Unique Brackets Reached");

    /** Bronze to Diamond from the left. Source: SBU raw recording 2026-12-14_09-51-05 (not committed); VERIFIED */
    static final TextPattern BRACKET = TextPattern.of("menu.garden.crop_brackets",
            "(?<dots>[\u25CF\u25CC]{5}) " + CROP_NAME,
            "\u25CF\u25CF\u25CF\u25CC\u25CC Wheat",
            "\u25CC\u25CC\u25CC\u25CC\u25CC Sugar Cane",
            "\u25CF\u25CF\u25CC\u25CC\u25CC Melon Slice");

    static final List<TextPattern> ALL = List.of(BRACKETS, BRACKET, TAB, TAB_CHANCE, CROP, STATS, TOTAL, DETAIL, TIER, UPGRADES,
            UPGRADE, ANITA, TICKETS, EXTRA, GAIN, BONUS, GARDEN, HEADER, CHANCE, INFESTATION);
}
