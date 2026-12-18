package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class RodPartPatternsTest {
    @Test
    void examples() {
        for (String line : RodPartPatterns.PART.examples()) {
            var match = RodPartPatterns.PART.compiled().matcher(line);
            assertTrue(match.matches(), line);
            assertEquals(line.substring(0, 1), match.group("icon"));
            boolean empty = line.endsWith(" NONE");
            assertEquals(empty ? line.substring(2, line.lastIndexOf(' ')) : null, match.group("empty"));
            assertEquals(empty ? null : line.substring(2), match.group("name"));
            assertEquals(empty ? null : line.substring(line.lastIndexOf(' ') + 1), match.group("type"));
        }
    }

    @Test
    void rejectsOtherText() {
        for (String line : List.of("Treasure Hook", "? Treasure Hook", "\u0DAE Hook", "\u0DAE Treasure Hook extra",
                "Only catch items and treasure", "[MVP+] Someone: \u0DAE Treasure Hook")) {
            assertFalse(RodPartPatterns.PART.compiled().matcher(line).matches(), line);
        }
    }
}
