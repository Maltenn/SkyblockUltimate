package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class FrogCatalogTest {
    @Test
    void uniqueAndSearchable() {
        var frogs = FrogCatalog.all();
        assertEquals(12, frogs.size());
        assertEquals(12, frogs.stream().map(FrogCatalog.Frog::key).distinct().count());
        assertEquals(12, frogs.stream().map(FrogCatalog.Frog::idBase).distinct().count());
        assertEquals("Bullfrog", FrogCatalog.byName("bullfrog").orElseThrow().name());
        assertEquals(frogs.getLast(), FrogCatalog.byName("Puddle Jumper").orElseThrow());
        assertEquals(frogs.getLast(), FrogCatalog.byName("puddle-jumper").orElseThrow());
        assertEquals(new FrogCatalog.Variant(FrogCatalog.byKey("reality_hopper").orElseThrow(), TrophyTier.GOLD),
                FrogCatalog.byItemId("REALITY_HOPPER_GOLD").orElseThrow());
        assertTrue(FrogCatalog.byItemId("BLOBFISH_GOLD").isEmpty());
    }

    @Test
    void everyFrogSaysHowToCatchItAndWhatItIsWorth() {
        for (var frog : FrogCatalog.all()) {
            assertTrue(frog.how().length() <= 40, frog.how());
            for (int i = 1; i < 4; i++) assertTrue(frog.lotus().get(i) > frog.lotus().get(i - 1), frog.name());
        }
        assertEquals(java.util.List.of(8, 16, 32, 64), FrogCatalog.all().getFirst().lotus());
    }
}
