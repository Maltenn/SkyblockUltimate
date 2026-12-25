package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** The lore of a day in the calendar's month page, with the resource pack's icons already removed. */
final class ContestCalendarPatterns {
    private ContestCalendarPatterns() {}

    /** Source: SkyHanni GardenNextJacobContest.kt, SBU raw recording 2026-12-14_09-51-05; OBSERVED */
    static final TextPattern CONTEST = TextPattern.anchored("menu.garden.calendar_contest",
            "Jacob's Farming Contest", "(?:.+: )?Jacob's Farming Contest(?: \\([\\dhms ]+\\))?",
            "12:00 am-11:59 pm: Jacob's Farming Contest", "12:00 am-11:59 pm: Jacob's Farming Contest (16m 15s)",
            "12:00 am-11:59 pm: Jacob's Farming Contest (01h 16m 15s)", "12:00 am-11:59 pm: Jacob's Farming Contest (7h)");

    /**
     * A plain crop has a circle. The crop that Anita's accessory boosts has an icon there instead, which is gone here.
     * Source: SkyHanni GardenNextJacobContest.kt, SBU raw recording 2026-12-14_09-51-05; OBSERVED
     */
    static final TextPattern CROP = TextPattern.of("menu.garden.calendar_crop",
            "(?:(?<plain>○) *|[☘\\p{Co}] *)?(?<crop>\\p{L}[\\p{L} ]*)",
            "○ Sugar Cane", "○ Potato", "Sunflower", "○ Melon Slice", "\uE051 Mushroom", "○ Cocoa Beans");
}
