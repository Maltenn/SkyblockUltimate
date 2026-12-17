package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate.Season;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import org.junit.jupiter.api.Test;

class MythTermTest {
    @Test
    void electionAndNewYear() {
        var boundary = SkyblockCalendar.startOf(92, new SkyblockDate(Season.LATE_SPRING, 27));
        assertEquals(91, MythTerm.termYear(boundary.minusMillis(1)));
        assertEquals(92, MythTerm.termYear(boundary));
        assertEquals(92, MythTerm.termYear(SkyblockCalendar.startOf(92, new SkyblockDate(Season.EARLY_SUMMER, 1))));
        assertEquals(92, MythTerm.termYear(SkyblockCalendar.startOf(93, new SkyblockDate(Season.EARLY_SPRING, 1))));
    }
}
