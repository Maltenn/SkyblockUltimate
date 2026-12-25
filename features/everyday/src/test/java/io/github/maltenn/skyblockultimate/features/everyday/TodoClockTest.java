package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.TodoClock.*;
import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class TodoClockTest {
    private static final ZoneId ET = ZoneId.of("America/New_York");

    private static TodoTask daily(int hour) {
        return new TodoTask("a", "A", "daily", hour, 0, 1, "", "", "", "", List.of());
    }

    private void boundary(int hour, String start, String end, String date) {
        Instant from = Instant.parse(start), to = Instant.parse(end);
        var task = daily(hour);
        assertNotEquals(date, period(task, from.minusSeconds(1), ET));
        assertEquals(date, period(task, from, ET));
        assertEquals(date, period(task, to.minusSeconds(1), ET));
        assertEquals(to, nextReset(task, from, ET, Optional.empty()).orElseThrow());
        assertEquals(0, current(task, new TodoState(date, 1, from.toEpochMilli()), to, ET).progress());
    }

    @Test void daylightSaving() {
        boundary(0, "2026-03-08T05:00:00Z", "2026-03-09T04:00:00Z", "2026-03-08");
        boundary(5, "2026-03-07T10:00:00Z", "2026-03-08T09:00:00Z", "2026-03-07");
        boundary(0, "2026-11-01T04:00:00Z", "2026-11-02T05:00:00Z", "2026-11-01");
        boundary(5, "2026-10-31T09:00:00Z", "2026-11-01T10:00:00Z", "2026-10-31");
        boundary(2, "2026-03-08T07:00:00Z", "2026-03-09T06:00:00Z", "2026-03-08");
        boundary(1, "2026-11-01T05:00:00Z", "2026-11-02T06:00:00Z", "2026-11-01");
    }

    @Test void cooldownAndOnce() {
        var task = TodoTemplates.ALL.get("routine").getFirst();
        var state = new TodoState("", 1, 0);
        var end = Instant.EPOCH.plusSeconds(43200);
        assertEquals(Optional.of(end), nextReset(task, Instant.EPOCH, ET, Optional.of(Instant.EPOCH)));
        assertEquals(state, current(task, state, end.minusMillis(1), ET));
        assertEquals(TodoState.EMPTY, current(task, state, end, ET));
        var once = new TodoTask("x", "X", "once", 0, 0, 1, "", "", "", "", List.of());
        assertEquals(Optional.empty(), nextReset(once, end, ET, Optional.of(Instant.EPOCH)));
        assertEquals(1, current(once, new TodoState("once", 1, 0), end, ET).progress());
    }

    @Test void storage() {
        var state = new TodoState("2026-01-01", 5, 1234);
        assertEquals(state, TodoState.decode(state.encode()));
        for (String bad : List.of("", "broken", "bad|1|1", "once|f|1", "|-1|0", "|101|1", "|1|-3"))
            assertEquals(TodoState.EMPTY, TodoState.decode(bad));
    }

    @Test void weekdays() {
        var task = new TodoTask("a", "A", "Friday, mon", 19, 0, 1, "", "", "", "", List.of());
        assertEquals("mon,fri", task.reset());
        assertTrue(task.description().contains("every mon, fri at 19:00"));
        // 2026-12-25 is a Friday.
        var evening = Instant.parse("2026-12-26T00:30:00Z");
        assertEquals("2026-12-25", period(task, evening, ET));
        assertEquals("2026-12-21", period(task, evening.minusSeconds(3600), ET));
        assertEquals(Optional.of(Instant.parse("2026-12-29T00:00:00Z")), nextReset(task, evening, ET, Optional.empty()));
        var done = new TodoState("2026-12-25", 1, evening.toEpochMilli());
        assertEquals(1, current(task, done, evening.plusSeconds(86_400), ET).progress());
        assertEquals(0, current(task, done, Instant.parse("2026-12-29T00:00:00Z"), ET).progress());
        assertThrows(IllegalArgumentException.class, () -> new TodoTask("a", "A", "someday", 0, 0, 1, "", "", "", "", List.of()));
        assertThrows(IllegalArgumentException.class, () -> new TodoTask("a", "A", ",", 0, 0, 1, "", "", "", "", List.of()));
        assertThrows(IllegalArgumentException.class, () -> new TodoTask("a", "A", "monkey", 0, 0, 1, "", "", "", "", List.of()));
    }

    @Test void daysOfTheMonth() {
        var task = new TodoTask("a", "A", "last, 15,1", 5, 0, 1, "", "", "", "", List.of());
        assertEquals("1,15,31", task.reset());
        assertTrue(task.description().contains("every month, day 1, 15, last at 5:00"));
        assertTrue(task.description("12h").contains("last at 5 AM"));
        // Midnight in New York is 05:00 UTC in winter, so 5:00 there is 10:00 UTC.
        assertEquals("2026-12-15", period(task, Instant.parse("2026-12-31T09:59:00Z"), ET));
        assertEquals("2026-12-31", period(task, Instant.parse("2026-12-31T10:00:00Z"), ET));
        // February ends on day 28, and day 31 falls there.
        var february = Instant.parse("2027-02-20T12:00:00Z");
        assertEquals(Optional.of(Instant.parse("2027-02-28T10:00:00Z")), nextReset(task, february, ET, Optional.empty()));
        var first = new TodoTask("b", "B", "1", 0, 0, 1, "", "", "", "", List.of());
        assertEquals(Optional.of(Instant.parse("2027-03-01T05:00:00Z")), nextReset(first, february, ET, Optional.empty()));
        for (String wrong : List.of("0", "32", "1,99", "1,mon"))
            assertThrows(IllegalArgumentException.class, () -> new TodoTask("a", "A", wrong, 0, 0, 1, "", "", "", "", List.of()));
    }
}
