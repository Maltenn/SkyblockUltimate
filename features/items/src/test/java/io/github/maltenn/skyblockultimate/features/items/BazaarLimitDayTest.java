package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.List;
import java.util.TimeZone;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

class BazaarLimitDayTest {
    private static final Instant START = Instant.parse("2026-12-21T00:00:00Z");

    @Test
    @ResourceLock(Resources.TIME_ZONE)
    void utcOnlyEvenAcrossClockCorrections() {
        var original = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"));
            var day = new BazaarLimitDay();
            day.add(START.minusSeconds(1), true, 24);
            assertEquals(1, day.read(START.minusSeconds(1)).seconds());
            day.add(START, false, 5);
            assertEquals(new BazaarLimitDay.Snapshot(0, 5, 1, 0, 86400), day.read(START));
            day.add(START.minusSeconds(3600), true, 3);
            assertEquals(8, day.read(START).total());
            assertEquals(0, day.read(START.plusSeconds(7 * 86400)).trades());
        } finally {
            TimeZone.setDefault(original);
        }
    }

    @Test
    void capsEachTradeAndKeepsFractions() {
        var day = new BazaarLimitDay();
        double cap = Integer.MAX_VALUE;
        assertEquals(0, day.add(START, true, 0));
        assertEquals(cap, day.add(START, false, cap));
        assertEquals(cap, day.add(START, true, cap + 1));
        day.add(START, true, 4.2);
        var expected = new BazaarLimitDay.Snapshot(cap + 4.2, cap, 3, 1, 86400);
        assertEquals(expected, day.read(START));
        assertEquals(expected, BazaarLimitDay.load(START, day.encode(START) + "|new").read(START));
        assertEquals(0, BazaarLimitDay.load(START.plusSeconds(86400), day.encode(START)).read(START).trades());
    }

    @Test
    void rejectsCorruptionAsAUnit() {
        for (String label : List.of("", "2026-12-21|1", "2026-12-22|1|0|1|0|0", "2026-12-21|-1|2|1|0|0",
                "2026-12-21|1|NaN|1|0|0", "2026-12-21|1|0|1|Infinity|0", "2026-12-21|1|0|-1|0|0",
                "2026-12-21|1|0|oops|0|0", "2026-12-21|1|0|1|0|9")) {
            assertEquals(0, BazaarLimitDay.load(START, label).read(START).trades(), label);
        }
    }
}
