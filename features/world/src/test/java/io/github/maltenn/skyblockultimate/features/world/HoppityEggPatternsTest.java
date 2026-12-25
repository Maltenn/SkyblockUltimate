package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.api.skyblock.HoppityEggPatterns.*;
import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.domain.text.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class HoppityEggPatternsTest {
    @Test void catalogue() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni HoppityEggsManager.kt egg.spawned and ChatFilter.kt hoppity-egg-appear", SPAWN);
        catalog.observed("SkyHanni HoppityEggsManager.kt egg.found", FOUND);
        catalog.observed("SkyHanni HoppityEggsManager.kt egg.alreadycollected", ALREADY);
        catalog.observed("SkyHanni HoppityEggsManager.kt egg.noneleft", NONE);
        catalog.observed("SkyHanni HoppityEggsManager.kt egg.notevent", OFF);
        catalog.observed("SkyHanni ChatFilter.kt hoppity-begin", BEGIN);
        catalog.observed("SkyHanni HoppityEggsShared.kt egg.shared", HANNI);
        catalog.observed("Skyblocker EggFinder.java shareLocation", BLOCKER);
        assertEquals(8, catalog.entries().size());
        for (var entry : catalog.entries()) {
            var p = entry.declared();
            assertEquals(Confidence.OBSERVED, entry.confidence());
            for (String line : p.examples()) assertTrue(catalog.compiled(p).matcher(line).matches());
            for (String bad : List.of("Party > A: " + SPAWN.examples().getFirst(),
                    "HOPPITY'S HUNT You found a Hitman Egg!",
                    "HOPPITY'S HUNT You found a Side Dish Egg in the Chocolate Factory!",
                    "HOPPITY'S HUNT You found a Stray Rabbit!", "HOPPITY'S HUNT You found Arnie (COMMON)!",
                    "You have already collected this Chocolate Breakfast Egg!",
                    "There are no hidden Chocolate Rabbit Eggs nearby!",
                    "[SkyHanni] Breakfast Chocolate Egg located at 142, 71, -453"))
                assertFalse(p.compiled().matcher(bad).matches());
        }
        assertFalse(SPAWN.compiled().matcher("HOPPITY'S HUNT You found a Chocolate Lunch Egg on a lower platform!").matches());
        assertEquals(EggMeal.DEJEUNER, EggMeal.parse("Déjeune"));
        assertEquals(EggMeal.DEJEUNER, EggMeal.parse("Déjeuner"));
        for (String author : List.of("[264] [MVP+] Player1", "[264] ♫ Player1", "♫ [✌] [Gamer] [MVP+] Player1",
                "[179] [MVP+] Player1 ♲", "[164] ᛝ Player1", "Co-op > Player1", "Guild > ⚔ [MVP++] Player1 [Em]")) {
            var shared = HANNI.compiled().matcher(author + ": [SkyHanni] Déjeuner Chocolate Egg located at x: 1, y: 70, z: -2");
            assertTrue(shared.matches(), author);
            assertEquals("Player1", shared.group("sender"));
        }
        assertTrue(BLOCKER.compiled().matcher("Guild > [VIP] " + BLOCKER.examples().getFirst()).matches());
    }
}
