package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import org.junit.jupiter.api.Test;

class ContestWindowTest {
    private final ContestWindow window = new ContestWindow();

    private void samples(long day, String list, String crop, int n) {
        var start = SkyblockCalendar.startOfDay(day);
        window.open(start, list);
        for (int i = 0; i < n; i++) window.sample(start.plusSeconds(i), "", crop);
    }

    @Test void oncePerDayAndOnlyOnAnExplicitEnd() {
        for (long day : new long[] {100, 103}) {
            samples(day, "Melon, Wheat", "wheat", 60);
            assertTrue(window.close(true).isEmpty());
            assertEquals(new ContestWindow.Guess(day, "wheat"), window.close(false).orElseThrow());
            assertTrue(window.close(false).isEmpty());
            samples(day, "Wheat", "Wheat", 100);
            assertTrue(window.close(false).isEmpty());
        }
    }

    @Test void sampleJustBeforeEndSignalKeepsTheOriginalDay() {
        samples(100, "Wheat", "Wheat", 60);
        window.sample(SkyblockCalendar.startOfDay(101), "", "");
        assertEquals(100, window.close(false).orElseThrow().day());
    }

    @Test void insufficientOrMissingEvidence() {
        samples(1, "Wheat", "Wheat", 59);
        assertTrue(window.close(false).isEmpty());
        samples(4, "Potato", "Wheat", 60);
        assertTrue(window.close(false).isEmpty());
        samples(7, "", "Wheat", 60);
        assertTrue(window.close(false).isEmpty());
        samples(10, "Wheat", "Wheat", 60);
        assertTrue(window.close(null).isEmpty());
        assertTrue(window.close(false).isEmpty());
    }
}
