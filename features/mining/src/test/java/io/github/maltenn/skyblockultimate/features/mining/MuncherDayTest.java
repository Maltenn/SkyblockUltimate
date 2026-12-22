package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class MuncherDayTest {
    private static final LocalDate DATE = LocalDate.of(2026, 12, 31);
    private static final MuncherDay EMPTY = MuncherDay.empty(DATE);
    private static final List<MuncherBook.Fossil> CYCLE = MuncherBook.ALL;

    @Test
    void noEpochAndCalendarDaysAcrossNewYear() {
        assertNull(EMPTY.forecast(0));
        assertNull(EMPTY.forecast(1));
        var day = EMPTY.ask(CYCLE.getFirst());
        for (int n : List.of(1, 8, 30)) {
            assertEquals(CYCLE.get(n % 8), day.roll(DATE.plusDays(n)).forecast(0));
        }
    }

    @Test
    void easternDayLength() {
        for (int month : List.of(3, 11)) {
            var date = LocalDate.of(2026, month, month == 3 ? 8 : 1);
            var now = date.atStartOfDay(MuncherDay.RESET).toInstant();
            var day = MuncherDay.empty(date).ask(CYCLE.getLast());
            long seconds = day.secondsLeft(now);
            assertEquals((month == 3 ? 23 : 25) * 3600L, seconds);
            assertEquals(date, MuncherDay.today(now.plusSeconds(seconds - 1)));
            assertEquals(CYCLE.getFirst(), day.roll(MuncherDay.today(now.plusSeconds(seconds))).forecast(0));
        }
    }

    @Test
    void twoMissesPauseAndTwoDistinctFitsResume() {
        var one = EMPTY.ask(CYCLE.getFirst()).roll(DATE.plusDays(1)).ask(CYCLE.get(2));
        assertEquals(CYCLE.get(3), one.forecast(1));
        var two = one.roll(DATE.plusDays(2)).ask(CYCLE.get(4));
        assertNull(two.forecast(1));
        var three = MuncherDay.restore(two.save(), DATE.plusDays(3)).ask(CYCLE.get(5));
        assertNull(three.ask(CYCLE.get(5)).forecast(1));
        assertEquals(CYCLE.get(7), three.roll(DATE.plusDays(4)).ask(CYCLE.get(6)).forecast(1));
    }

    @Test
    void persistenceAndCorruption() {
        var fed = EMPTY.ask(CYCLE.get(2)).finish();
        assertEquals(fed, MuncherDay.restore(fed.save(), DATE));
        assertFalse(MuncherDay.restore(fed.save(), DATE.plusDays(1)).done());
        for (String bad : List.of("", "bad", fed.save().replace("HELIX", "HELIX_FOSSIL"),
                fed.save().replace("true", "yes"), fed.save().replace("NORMAL", "broken"))) {
            assertEquals(EMPTY, MuncherDay.restore(bad, DATE));
        }
    }
}
