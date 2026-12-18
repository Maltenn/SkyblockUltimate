package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.time.Instant;
import java.util.List;

final class CultSchedule {
    // Source: SkyHanni FallenStarCultTimer.kt (days 7/14/21/28, 00:00 to 06:00)
    static final List<Integer> DAYS = List.of(7, 14, 21, 28);
    static final long LENGTH_SECONDS = 300;

    private CultSchedule() {}

    record Meeting(Instant start, Instant end) {
        boolean active(Instant now) {
            return !now.isBefore(start) && now.isBefore(end);
        }
    }

    static Meeting current(Instant now) {
        long today = Math.max(0, SkyblockCalendar.dayIndex(now));
        for (long day = today; day < today + 40; day++) {
            Instant start = SkyblockCalendar.startOfDay(day);
            if (!DAYS.contains(SkyblockCalendar.at(start).date().day())) continue;
            Instant end = start.plusSeconds(LENGTH_SECONDS);
            if (now.isBefore(end)) return new Meeting(start, end);
        }
        throw new IllegalStateException("No Cult meeting within a month");
    }
}
