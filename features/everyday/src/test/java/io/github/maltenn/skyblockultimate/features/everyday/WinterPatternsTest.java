package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class WinterPatternsTest {
    @Test
    void examplesAndRejects() {
        for (var group : List.of(WinterPatterns.ALL, SeasonLockedPatterns.ALL)) {
            for (var pattern : group) {
                for (String line : pattern.examples()) assertTrue(pattern.compiled().matcher(line).matches(), line);
            }
        }
        var spawn = WinterPatterns.SPAWN.compiled();
        var match = spawn.matcher("WOAH! Fish_1 summoned two Reindrakes from the depths!");
        assertTrue(match.matches());
        assertEquals("Fish_1", match.group("player"));
        assertEquals("two", match.group("count"));
        assertFalse(spawn.matcher("Party > Alice: " + WinterPatterns.SPAWN.examples().getFirst()).matches());
        assertFalse(WinterPatterns.WAVE.compiled().matcher("Wave: 2").matches());
        assertFalse(SeasonLockedPatterns.LOCKED.compiled().matcher("Jerry's Workshop is only available").matches());
        for (String season : List.of("Early Spring", "Summer", "Late Autumn", "Winter")) {
            assertTrue(SeasonLockedPatterns.LOCKED.compiled().matcher(
                    "Place is only available during the season of " + season + "!").matches());
        }
    }

    @Test
    void wholeDurationsOnly() {
        assertEquals(3600L, WinterPatterns.seconds("1h"));
        assertEquals(7500L, WinterPatterns.seconds("2h 5m"));
        assertEquals(45L, WinterPatterns.seconds("45s"));
        assertEquals(93784L, WinterPatterns.seconds("1d 2h 3m 4s"));
        assertEquals(3723L, WinterPatterns.seconds("1:02:03"));
        assertEquals(32L, WinterPatterns.seconds("0:32"));
        for (String junk : List.of("", "unknown", "5m?", "0:60", "1:2", "2m 1h", "1:00:")) {
            assertNull(WinterPatterns.seconds(junk));
        }
    }
}
