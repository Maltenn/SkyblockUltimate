package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class PestBaitPatternsTest {
    @Test
    void exactTrapNamesOnly() {
        var pattern = PestBaitPatterns.TRAP_MENU.compiled();
        for (String trap : List.of("Pest", "Mouse", "Vermin")) {
            var match = pattern.matcher(trap + " Trap");
            assertTrue(match.matches());
            assertEquals(trap, match.group("trap"));
        }
        for (String title : List.of("Pest Traps", "SkyMart Pests", "Pesthunter Phillip", "Trap",
                "Pest Trap Upgrades", "Huntrap")) {
            assertFalse(pattern.matcher(title).matches(), title);
        }
    }
}
