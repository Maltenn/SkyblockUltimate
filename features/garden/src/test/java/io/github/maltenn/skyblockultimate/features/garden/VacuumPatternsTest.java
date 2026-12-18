package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import java.util.List;

class VacuumPatternsTest {
    @Test
    void examplesAndGroups() {
        for (var pattern : VacuumPatterns.ALL) {
            for (String line : pattern.examples()) {
                var match = pattern.compiled().matcher(line);
                assertTrue(match.matches(), line);
                if (pattern == VacuumPatterns.BAG) {
                    assertEquals(line.split(" ")[2], match.group("pests"));
                } else if (line.equals("INACTIVE")) {
                    assertEquals(line, match.group("inactive"));
                    assertNull(match.group("fortune"));
                } else {
                    assertEquals("200", match.group("fortune"));
                    assertEquals(line.substring(line.indexOf(' ') + 1), match.group("time"));
                    assertNull(match.group("inactive"));
                }
            }
        }
        for (String duration : List.of("29m", "5m 2s", "8s")) {
            assertTrue(VacuumPatterns.BONUS.compiled().matcher("+200\u2618 " + duration).matches());
        }
    }

    @Test
    void rejectsOtherCountersAndFragments() {
        for (String line : List.of("Vermin Bin: 19 Flies", "Pests Killed: 20", "Vacuum Bag: Pests",
                "+200", " 29m", "+200x 29m", "+200\u2618\u2618 8s")) {
            for (var pattern : VacuumPatterns.ALL) assertFalse(pattern.compiled().matcher(line).matches(), line);
        }
    }
}
