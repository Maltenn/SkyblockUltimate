package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class TrapReadTest {
    @Test void toolkit() {
        assertTrue(TrapRead.toolkit("Hunting Toolkit"));
        assertTrue(TrapRead.toolkit("Hunting Toolkit (2/2)"));
        for (String title : List.of("Hunting Box", "(1/3) Hunting Box", "Farming Toolkit", "Hunting Toolkits")) {
            assertFalse(TrapRead.toolkit(title), title);
        }
    }

    @Test void status() {
        assertTrue(TrapRead.empty(List.of("Status: EMPTY")));
        assertTrue(TrapRead.empty(List.of("  Status: EMPTY")));
        assertTrue(TrapRead.empty(List.of("Small Huntrap", "• Status: EMPTY (0)")));
        assertFalse(TrapRead.empty(List.of("Status: CAUGHT", "Status: ACTIVE", "Status: EMPTYING", "Empty")));
    }

    @Test void tiers() {
        assertEquals(Optional.of("small"), TrapRead.tier("RETIA_BASICA"));
        assertEquals(Optional.of("medium"), TrapRead.tier("RETIA_MELIORA"));
        assertEquals(Optional.of("large"), TrapRead.tier("RETIA_ROBUSTA"));
        assertEquals(Optional.of("greater"), TrapRead.tier("RETIA_FORTA"));
        assertEquals(Optional.of("astral"), TrapRead.tier("RETIA_SUPREMA"));
        assertTrue(TrapRead.tier("HUNTING_TOOLKIT").isEmpty());
        assertTrue(TrapRead.tier("SBU_MENU_ICON").isEmpty());
    }
}
