package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class TemplePatternsTest {
    @Test void matchesWholeAreaOnly() {
        for (String name : List.of("Desert Temple", "Torrhus Springs")) {
            var match = TemplePatterns.AREA.compiled().matcher(name);
            assertTrue(match.matches());
            assertEquals(name, match.group("area"));
        }
        for (String name : List.of("Torrhus Canyon", "Desert Temple x2", "Spring Path")) {
            assertFalse(TemplePatterns.AREA.compiled().matcher(name).matches());
        }
    }
}
