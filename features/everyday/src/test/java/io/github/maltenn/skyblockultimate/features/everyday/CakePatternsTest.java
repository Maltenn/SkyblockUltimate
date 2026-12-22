package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.*;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.everyday.CakePatterns.*;
import io.github.maltenn.skyblockultimate.domain.text.*;

class CakePatternsTest {
    @Test void catalogue() {
        var catalog = new PatternCatalog();
        Cakes.registerPatterns(catalog::observed, catalog::unverified);
        assertEquals(9, catalog.entries().size());
        for (var entry : catalog.entries()) {
            assertEquals(Confidence.OBSERVED, entry.confidence());
            assertFalse(entry.source().isBlank());
        }
        for (var pattern : ALL) {
            assertTrue(catalog.contains(pattern.key()));
            for (var line : pattern.examples()) {
                assertTrue(catalog.compiled(pattern).matcher(line).matches(), line);
                assertTrue(pattern.compiled().matcher("  " + line + " ").matches(), line);
            }
        }
        var purchase = PURCHASED.compiled().matcher("You purchased New Year Cake (Year 1,000) for 2.5M coins!");
        assertTrue(purchase.matches());
        assertEquals("1,000", purchase.group("year"));
    }

    @Test void rejects() {
        for (var line : List.of("New Year Cake", "New Year Cake (Year )", "Slice of New Year Cake",
                "New Year Cake (Year 12) x2", "Century Cake (Year 12)", "You purchased New Year Cake Bag for 250,000 coins!",
                "You claimed a New Year Cake! Click", "[NPC] Baker: You claimed a New Year Cake!",
                "New Year Cake Bag (2/2)", "Ender Chest Upgrade", "Ender Chest (0/5)", "Backpack (Slot #3)",
                "Chest Upgrade", "Treasure Chest", "Baker's Shop", "Current Bonus: +51 Defense", "Next Bonus: +52 Health")) {
            for (var pattern : ALL) assertFalse(pattern.compiled().matcher(line).matches(), line);
        }
        assertFalse(NAME.compiled().matcher("New Year Cake Bag").matches());
    }
}
