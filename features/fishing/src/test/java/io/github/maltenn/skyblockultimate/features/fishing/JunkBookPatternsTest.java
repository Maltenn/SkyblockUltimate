package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class JunkBookPatternsTest {
    @Test
    void separatesLevelFromFullName() {
        var pattern = JunkBookPatterns.ENCHANT;
        for (String line : pattern.examples()) {
            var match = pattern.compiled().matcher(line);
            assertTrue(match.matches(), line);
            int split = line.lastIndexOf(' ');
            assertEquals(line.substring(0, split), match.group("name"));
            assertEquals(line.substring(split + 1), match.group("level"));
        }
        var ten = pattern.compiled().matcher("Compact X");
        assertTrue(ten.matches());
        assertEquals("X", ten.group("level"));
    }

    @Test
    void rejectsUnrelatedLines() {
        for (String line : List.of("Enchanted Book", "Combinable in Anvil", "COMMON", "Corruption",
                "Corruption I extra", "Compact VII 152,004", "[MVP+] Someone: Corruption I", "")) {
            assertFalse(JunkBookPatterns.ENCHANT.compiled().matcher(line).matches(), line);
        }
    }
}
