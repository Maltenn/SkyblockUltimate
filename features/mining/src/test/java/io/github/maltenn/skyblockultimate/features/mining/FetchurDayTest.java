package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class FetchurDayTest {
    @Test
    void midnightMovesWithEasternTime() {
        for (String stamp : List.of("2026-12-01T05:00:00Z", "2026-07-01T04:00:00Z")) {
            Instant midnight = Instant.parse(stamp);
            LocalDate date = LocalDate.parse(stamp.substring(0, 10));
            assertEquals(date.minusDays(1), FetchurDay.etDate(midnight.minusSeconds(60)));
            assertEquals(date, FetchurDay.etDate(midnight));
            assertEquals(60, FetchurDay.secondsToReset(midnight.minusSeconds(60)));
        }
        Instant spring = Instant.parse("2026-03-08T05:00:00Z");
        assertEquals(spring.plusSeconds(23 * 3600), FetchurDay.nextReset(spring));
        assertEquals(25 * 3600, FetchurDay.secondsToReset(Instant.parse("2026-11-01T04:00:00Z")));
    }

    @Test
    void labelsRoundTripAndIsolateDamage() {
        var learned = Map.of(1, "firework", 31, "door");
        assertEquals(learned, FetchurDay.restoreLearned(FetchurDay.saveLearned(learned)));
        assertEquals(Map.of(1, "door"), FetchurDay.restoreLearned("1=door;32=door;2=junk;x=door"));
        LocalDate date = LocalDate.of(2026, 12, 1);
        for (var day : List.of(FetchurDay.start(date, learned), FetchurDay.start(date, Map.of()),
                new FetchurDay(date, "", "its a hint", FetchurDay.Source.ASKED, true))) {
            assertEquals(day, FetchurDay.restore(day.save()).orElseThrow());
        }
        for (String saved : List.of("", "broken", "bad|door|ASKED|false|hint",
                "2026-12-01|door|ASKED|junk|hint", "2026-12-01|junk|PREDICTED|false|")) {
            assertTrue(FetchurDay.restore(saved).isEmpty());
        }
    }
}
