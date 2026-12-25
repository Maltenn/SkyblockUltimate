package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReminderTimeTest {
    private static final ZoneId ZONE = ZoneId.of("Europe/Berlin");
    /** 18:30 in Berlin. */
    private static final Instant NOW = Instant.parse("2026-12-24T17:30:00Z");

    private static void reads(String input, String due, String text) {
        var read = ReminderTime.parse(input, NOW, ZONE);
        assertEquals(List.of(Instant.parse(due), text), List.of(read.due(), read.text()), input);
    }

    @Test
    void lengths() {
        reads("30m Check the Forge", "2026-12-24T18:00:00Z", "Check the Forge");
        reads("1h30m forge", "2026-12-24T19:00:00Z", "forge");
        reads("1h 30m forge", "2026-12-24T19:00:00Z", "forge");
        reads("in 90s forge", "2026-12-24T17:31:30Z", "forge");
        reads("me in 20 minutes to sell", "2026-12-24T17:50:00Z", "to sell");
        reads("2 hours 5 min x", "2026-12-24T19:35:00Z", "x");
        reads("1d12h x", "2026-12-26T05:30:00Z", "x");
        reads("30M Forge", "2026-12-24T18:00:00Z", "Forge");
        reads("5m 3 kuudra runs", "2026-12-24T17:35:00Z", "3 kuudra runs");
        reads("5m", "2026-12-24T17:35:00Z", "");
    }

    @Test
    void timesOfDayAreLocalAndAlwaysAhead() {
        reads("20:00 Dark Auction", "2026-12-24T19:00:00Z", "Dark Auction");
        reads("at 8pm x", "2026-12-24T19:00:00Z", "x");
        reads("8:30 PM x", "2026-12-24T19:30:00Z", "x");
        reads("12am x", "2026-12-24T23:00:00Z", "x");
        reads("4:00 x", "2026-12-25T03:00:00Z", "x");
        reads("18:30 x", "2026-12-25T17:30:00Z", "x");
        reads("tomorrow 8am dailies", "2026-12-25T07:00:00Z", "dailies");
        reads("tomorrow at 20:00 x", "2026-12-25T19:00:00Z", "x");
        reads("20:00 tomorrow x", "2026-12-25T19:00:00Z", "x");
    }

    @Test
    void aTimeOfDayKeepsItsHourOverADaylightSavingChange() {
        var before = Instant.parse("2026-10-24T18:00:00Z"); // 20:00, the clock goes back that night
        assertEquals(Instant.parse("2026-10-25T07:00:00Z"), ReminderTime.parse("tomorrow 8am x", before, ZONE).due());
        assertEquals(Instant.parse("2026-10-25T18:00:00Z"), ReminderTime.parse("24h x", before, ZONE).due(), "a length is a length");
        var spring = Instant.parse("2026-03-28T18:00:00Z"); // 19:00, the clock goes ahead that night
        assertEquals(Instant.parse("2026-03-29T06:00:00Z"), ReminderTime.parse("tomorrow 8am x", spring, ZONE).due());
        assertEquals(Instant.parse("2026-03-29T01:30:00Z"), ReminderTime.parse("tomorrow 2:30 x", spring, ZONE).due(),
                "2:30 does not exist: 3:30");
    }

    @Test
    void theHourThatComesTwiceIsStillAhead() {
        var firstPass = Instant.parse("2026-10-25T00:45:00Z"); // 2:45, and 2:30 comes once more
        assertEquals(Instant.parse("2026-10-25T01:30:00Z"), ReminderTime.parse("2:30 x", firstPass, ZONE).due());
        var secondPass = Instant.parse("2026-10-25T01:45:00Z");
        assertEquals(Instant.parse("2026-10-26T01:30:00Z"), ReminderTime.parse("2:30 x", secondPass, ZONE).due());
    }

    @Test
    void anythingElseIsAskedAgain() {
        for (String wrong : new String[] {"", "forge", "30 forge", "25:00 x", "8:75 x", "13pm x", "0am x", "tomorrow x",
                "in the forge", "0m x", "31d x", "999d x"}) {
            assertThrows(IllegalArgumentException.class, () -> ReminderTime.parse(wrong, NOW, ZONE), wrong);
        }
    }

    @Test
    void words() {
        assertEquals("in 1h 30m · 20:00", ReminderWords.when(Instant.parse("2026-12-24T19:00:00Z"), NOW, ZONE, "24h"));
        assertEquals("in 13h 30m · tomorrow 8:00", ReminderWords.when(Instant.parse("2026-12-25T07:00:00Z"), NOW, ZONE, "24h"));
        assertEquals("in 9d 13h · Jan 3 8:00", ReminderWords.when(Instant.parse("2027-01-03T07:00:00Z"), NOW, ZONE, "24h"));
        assertEquals("in 13h 30m · tomorrow 8:00 AM",
                ReminderWords.when(Instant.parse("2026-12-25T07:00:00Z"), NOW, ZONE, "12h"));
        assertEquals("now", ReminderWords.when(NOW.minusSeconds(59), NOW, ZONE, "24h"));
        assertEquals("3m ago", ReminderWords.when(NOW.minusSeconds(200), NOW, ZONE, "24h"));
    }
}
