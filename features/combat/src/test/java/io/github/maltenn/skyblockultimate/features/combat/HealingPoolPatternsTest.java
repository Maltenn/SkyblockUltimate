package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class HealingPoolPatternsTest {
    @Test
    void onlyExtinguishPets() {
        var catalog = new PatternCatalog();
        var wisp = HealingPoolPatterns.WISP;
        catalog.observed("SkyHanni GeorgeHelper.kt needed-pet.loreline and Skysoft pets.json", wisp);
        var pattern = catalog.compiled(wisp);
        for (String name : wisp.examples()) {
            assertTrue(pattern.matcher(name).matches());
            assertTrue(pattern.matcher("[Lvl 100] [3✦] ✦ " + name + " ✦").matches());
        }
        for (String name : List.of("Droplet Wisp", "Will-o'-wisp", "Hellwisp", "Blaze")) {
            assertFalse(pattern.matcher(name).matches());
        }
    }
}
