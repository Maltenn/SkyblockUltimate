package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.Test;

class QuizYearTest {
    @Test
    void midnightMargin() {
        Instant start = Instant.ofEpochSecond(SkyblockCalendar.EPOCH_SECOND + 500 * SkyblockCalendar.YEAR_SECONDS);
        assertEquals(Set.of(501), QuizYear.candidates(start.plusSeconds(SkyblockCalendar.YEAR_SECONDS / 2)));
        for (int offset : new int[]{-59, 0, 59}) {
            Instant now = start.plusSeconds(offset);
            assertEquals(Set.of(500, 501), QuizYear.candidates(now));
            assertTrue(QuizYear.matches(now, "Year 500"));
            assertTrue(QuizYear.matches(now, "501"));
            assertFalse(QuizYear.matches(now, "500 or 501"));
        }
    }
}
