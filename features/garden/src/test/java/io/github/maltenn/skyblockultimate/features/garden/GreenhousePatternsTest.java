package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GreenhousePatternsTest {
    @Test
    void capturesDuration() {
        for (String time : new String[]{"1h 40m 20s", "20s"}) {
            var match = GreenhousePatterns.NEXT_STAGE.compiled().matcher("Next Stage: " + time);
            assertTrue(match.matches());
            assertEquals(time, match.group("time"));
            assertEquals(time.equals("20s") ? 20 : 6020, GardenTab.seconds(match.group("time")).orElseThrow());
        }
    }

    @Test
    void rejectsLookalikes() {
        assertFalse(GreenhousePatterns.NEXT_STAGE.compiled().matcher("Next Stage:").matches());
        assertFalse(GreenhousePatterns.NEXT_STAGE.compiled().matcher("Next Stage: soon").matches());
        assertFalse(GreenhousePatterns.STATUS.compiled().matcher("Status:").matches());
        assertFalse(GreenhousePatterns.DROPS.compiled().matcher("Drops").matches());
        assertFalse(GreenhousePatterns.WATER_OK.compiled().matcher("This crop needs water!").matches());
        assertFalse(GreenhousePatterns.MENU.compiled().matcher("Crop Diagnostics Tool").matches());
        assertFalse(GreenhousePatterns.MENU.compiled().matcher("Crop Analyzer").matches());
    }
}
