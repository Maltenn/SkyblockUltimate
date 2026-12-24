package io.github.maltenn.skyblockultimate.features.world.fairy;

import static io.github.maltenn.skyblockultimate.features.world.fairy.FairySoulPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class FairySoulPatternsTest {
    @Test void catalogue() {
        var catalog = new PatternCatalog();
        for (var pattern : ALL) {
            catalog.observed(pattern == ISLAND ? "SkyHanni FastFairySoulsPathfinder.kt misc.fairy-souls.lore"
                    : "Skyblocker FairySouls.java and SkyHanni misc.fairy-souls." + (pattern == NEW ? "new" : "duplicate"),
                    pattern);
            var compiled = catalog.compiled(pattern);
            for (var other : ALL) for (String line : other.examples())
                assertEquals(pattern == other, compiled.matcher(line).matches(), line);
            for (String line : List.of("SOUL! You found an Enigma Soul!", "You have already found that Enigma Soul!",
                    "Party > SOUL! You found a Fairy Soul!", "Fairy Souls: abc/2", "Fairy Souls: 1/2 done"))
                assertFalse(compiled.matcher(line).matches());
        }
        assertFalse(catalog.compiled(NEW).matcher("Fairy Souls: 11/267").matches());
        for (String line : ISLAND.examples()) {
            var m = catalog.compiled(ISLAND).matcher(line);
            assertTrue(m.matches());
            assertEquals(line, "Fairy Souls: " + m.group("found") + "/" + m.group("total"));
        }
    }
}
