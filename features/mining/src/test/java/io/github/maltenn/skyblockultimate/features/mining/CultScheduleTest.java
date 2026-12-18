package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import org.junit.jupiter.api.Test;

class CultScheduleTest {
    @Test
    void endIsExclusive() {
        var start = SkyblockCalendar.startOfDay(6);
        var now = start.plusSeconds(150);
        var meeting = CultSchedule.current(now);
        assertTrue(meeting.active(now));
        assertEquals(start.plusSeconds(300), meeting.end());
        assertFalse(meeting.active(meeting.end()));
        assertEquals(SkyblockCalendar.startOfDay(13), CultSchedule.current(meeting.end()).start());
    }

    @Test
    void nextMonthAndYear() {
        for (int month : new int[]{0, 11}) {
            var after = SkyblockCalendar.startOfDay(month * 31 + 27).plusSeconds(301);
            assertEquals(SkyblockCalendar.startOfDay((month + 1) * 31 + 6), CultSchedule.current(after).start());
        }
    }
}
