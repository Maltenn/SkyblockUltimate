package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.time.Instant;

final class MythTerm {
    private static final int ELECTION = new SkyblockDate(SkyblockDate.Season.LATE_SPRING, 27).dayOfYear();

    private MythTerm() {}

    static int termYear(Instant now) {
        var time = SkyblockCalendar.at(now);
        return time.date().dayOfYear() < ELECTION ? time.year() - 1 : time.year();
    }
}
