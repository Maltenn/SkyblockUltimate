package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class GardenPatterns {
    private GardenPatterns() {}

    /** Source: SkyHanni CropMilestonesApi.kt; OBSERVED */
    static final TextPattern TAB = TextPattern.of("tab.garden.milestone",
            "[^A-Za-z]*([A-Za-z ]+) (\\d{1,2}): (MAX|\\d{1,3}(?:\\.\\d+)?%)",
            "Cocoa Beans 31: 68%", "Potato 32: 97.7%", "Potato 46: MAX", "Cocoa Beans 46: MAX");
    /**
     * Source: SBU raw recording 2026-12-14_09-51-05 (Crop Milestones menu, Roman tiers), Skyblocker
     * CropMilestonesAdder.java (Arabic tiers when the Roman numeral setting is off); OBSERVED
     */
    static final TextPattern ICON = TextPattern.of("menu.garden.milestone",
            "([A-Za-z ]+?)(?: Milestone)? (\\d{1,2}|[IVXL]{1,7})",
            "Wheat XXIII", "Potato XLV", "Melon Slice XXI", "Cocoa Beans XXI", "Moonflower XXXV", "Wild Rose XXII",
            "Wheat 12", "Cocoa Beans Milestone 46");
    /** Source: SkyHanni CropMilestonesApi.kt, SBU raw recording 2026-12-14_09-51-05; VERIFIED */
    static final TextPattern HARVEST = TextPattern.anchored("menu.garden.harvest", "Harvest ",
            "Harvest (.+?) on .+",
            "Harvest Wheat on your Garden to", "Harvest Cocoa Beans on your", "Harvest Sugar Cane on your Garden",
            "Harvest Melon Slice on your Garden", "Harvest Wild Rose on your Garden to");
    /** Source: SkyHanni CropMilestonesApi.kt, SBU raw recording 2026-12-14_09-51-05; VERIFIED */
    static final TextPattern TOTAL = TextPattern.anchored("menu.garden.total", "Total: ",
            "Total: (\\d{1,3}(?:,\\d{3}){1,4}|\\d{1,15}|\\d{1,6}(?:\\.\\d{1,3})?[kKmMbB])",
            "Total: 36,967,397", "Total: 1.5M", "Total: 64,849,230", "Total: 60");

    /** Source: SkyHanni ComposterDisplay.kt, TabWidget.kt, PestSpawnTimer.kt, SBU raw recording 2026-12-14_09-51-05 (Composter widget); OBSERVED */
    static final TextPattern NUMBER = TextPattern.of("tab.garden.number",
            "\\(?([0-9][0-9,]*(?:\\.\\d+)?)\\s*([kKmMbB]?)\\)?", "(0)", "8", "2k", "1.5M", "1,000", "2B", "220k", "60");
    /** Source: SkyHanni EffectApi.kt, PestSpawnTimer.kt, CalendarApi.kt; OBSERVED */
    static final TextPattern TIME = TextPattern.of("tab.garden.duration",
            "(?=\\d)(?:(\\d{1,6})d)?\\s*(?:(\\d{1,6})h)?\\s*(?:(\\d{1,6})m)?\\s*(?:(\\d{1,6})s)?",
            "1d 2h 58m 40s", "1h 58m 40s", "58m 40s", "1m 58s", "1m", "58s", "60m", "11m");
    /** Source: SkyHanni VisitorApi.kt; OBSERVED */
    static final TextPattern NAME = TextPattern.of("garden.name",
            "[^\\p{L}:]*(?<name>\\p{L}[^:]*)", "Emissary Carlton", "Madame Eleanor Q. Goldsworth III", "Lazy Miner");
    /** Source: Skyblocker JacobsContestWidget.java, SkyHanni GardenNextJacobContest.kt, SBU raw recording 2026-12-14_09-51-05; OBSERVED */
    static final TextPattern CROP = TextPattern.of("tab.garden.contest_crop",
            "[^\\p{L}:]*(?<crop>\\p{L}[^:]*?)(?:(?: ◆ | )?Top [\\d.]+%| ◆)?",
            "○ Cactus", "Carrot", "○ Melon", "Mushroom", "○ Pumpkin", "○ Wheat", "○ Wheat ◆ Top 1.5%");
    /** Source: Skyblocker JacobsContestWidget.java, SBU raw recording 2026-12-14_09-51-05 ("Starts In: 8m"); OBSERVED */
    static final TextPattern START = TextPattern.of("tab.garden.contest_start",
            "Starts [iI]n: (?<time>.+)", "Starts in: 9m", "Starts In: 1h 5m", "Starts In: 8m");
    /** Source: SkyHanni GardenVisitorTimer.kt, SBU raw recording 2026-12-14_09-51-05; OBSERVED */
    static final TextPattern QUEUE_FULL = TextPattern.of("tab.garden.visitor_queue_full",
            "(?i)Queue Full!?", "Queue Full!");
    /** Said until the player unlocks visitors. Source: SkyHanni GardenVisitorTimer.kt; OBSERVED */
    static final TextPattern VISITORS_LOCKED = TextPattern.of("tab.garden.visitors_locked",
            "(?i)Not Unlocked!?", "Not Unlocked!");
    /** Source: SkyHanni PestSpawnTimer.kt, SBU raw recording 2026-12-14_09-51-05 (MAX PESTS); OBSERVED */
    static final TextPattern PEST_COOLDOWN = TextPattern.of("tab.garden.pest_cooldown",
            "(?<ready>READY)|(?<max>MAX PESTS)|(?<time>(?:\\d{1,2}m)?\\s*(?:\\d{1,2}s)?(?<=[ms]))",
            "READY", "1m 58s", "1m", "58s", "MAX PESTS");
    /**
     * The whole number, or a short one with the last gain while it rises.
     * Source: SkyHanni ScoreboardPattern.kt (sowdust, sowdust-gained), SBU live recording 2026-12-14; OBSERVED
     */
    static final TextPattern SOWDUST = TextPattern.anchored("sidebar.garden.sowdust", "Sowdust: ",
            "Sowdust: (?<amount>\\d[\\d,]*(?:\\.(?<decimals>\\d+))?)(?<unit>[kKmMbB]?)(?: \\(\\+[\\d,.]+[kKmMbB]?\\))?",
            "Sowdust: 30,210,307", "Sowdust: 116,235,794", "Sowdust: 6.5k (+912)", "Sowdust: 30.1M (+798)",
            "Sowdust: 2.7B (+12)", "Sowdust: 10.7k (+3.3k)", "Sowdust: 10.7k (+1.2M)");
    /** Source: SBU raw recording 2026-12-14_09-51-05 (Atmospheric Filter lore, filled star on the season now); OBSERVED */
    static final TextPattern FILTER_SEASON = TextPattern.of("item.garden.filter_season",
            "[✦✧]\\s*(?<season>Spring|Summer|Autumn|Winter)", "✧ Spring", "✧ Summer", "✧ Autumn", "✦ Winter");
    /** Source: SBU raw recording 2026-12-14_09-51-05 (Atmospheric Filter lore), icons left out; OBSERVED */
    static final TextPattern FILTER_PERK = TextPattern.of("item.garden.filter_perk",
            "(?:(?:Grants|Earn) )?(?<perk>\\S.*?\\d+%?.*?)\\.?",
            "Grants +25 Farming Fortune.", "Grants +20 Farming Wisdom.", "Pests spawn 15% more often.",
            "Earn +5% Brass from Visitors.");
    /** Source: SkyHanni ComposterApi.kt, SBU raw recording 2026-12-14_09-51-05 (Time Left, Bonus); OBSERVED */
    static final TextPattern INACTIVE = TextPattern.of("tab.garden.inactive", "(?i)INACTIVE", "INACTIVE");
    /** Source: SkyHanni TabWidget.kt, SBU raw recording 2026-12-14_09-51-05 ("Full Traps: #1"); OBSERVED */
    static final TextPattern TRAPS = TextPattern.of("tab.garden.traps",
            "None|(?<list>#[0-9]+(?:, #[0-9]+)*)", "#1, #2, #3", "#2, #3", "#3", "None");
    /** Source: SkyHanni PestType.kt, SBU raw recording 2026-12-14_09-51-05 (Bestiary); OBSERVED */
    static final TextPattern PEST = TextPattern.of("garden.pest",
            "(?i)Fly|Beetle|Cricket|Moth|Locust|Slug|Rat|Mite|Mosquito|Earthworm|Firefly|Dragonfly"
                    + "|Praying Mantis|Lunar Moth|Field Mouse",
            "Fly", "Beetle", "Cricket", "Moth", "Locust", "Slug", "Rat", "Mite", "Mosquito", "Earthworm",
            "Firefly", "Dragonfly", "Praying Mantis", "Lunar Moth", "Field Mouse");
}
