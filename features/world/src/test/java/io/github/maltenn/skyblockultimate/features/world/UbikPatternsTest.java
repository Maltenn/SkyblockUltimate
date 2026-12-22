package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class UbikPatternsTest {
    @Test
    void observedFromSkyHanni() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni UbikReminder.kt", UbikPatterns.MENU, UbikPatterns.WAIT);
        assertEquals(2, catalog.entries().size());
        for (var entry : catalog.entries()) assertEquals(Confidence.OBSERVED, entry.confidence());
    }

    @Test
    void examplesAndUnitOrder() {
        long[] expected = {5025, 4980, 754, 720, 12};
        int i = 0;
        for (String line : UbikPatterns.WAIT.examples()) {
            var matcher = UbikPatterns.WAIT.compiled().matcher(line);
            assertTrue(matcher.matches());
            assertEquals(expected[i++], UbikPatterns.seconds(new TextMatch(UbikPatterns.WAIT, line, matcher)));
        }
        assertTrue(UbikPatterns.MENU.compiled().matcher("Split or Steal").matches());
        assertFalse(UbikPatterns.MENU.compiled().matcher("Split or Steal?").matches());
        String example = UbikPatterns.WAIT.examples().getLast();
        for (String bad : List.of("", "1m 2h", "1h 2h", "12", "1s 2m", "1m 2m")) {
            assertFalse(UbikPatterns.WAIT.compiled().matcher(example.replace("12s", bad)).matches());
        }
        assertFalse(UbikPatterns.WAIT.compiled().matcher("Sam: " + example).matches());
        assertFalse(UbikPatterns.WAIT.compiled().matcher(example.substring(0, example.length() - 1)).matches());
        assertFalse(UbikPatterns.WAIT.compiled().matcher("SPLIT! You need to wait 12s").matches());
    }
}
