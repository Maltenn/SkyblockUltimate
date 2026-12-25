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
        assertEquals(64, FrogCatalog.byKey("common_frog").orElseThrow().lotus(TrophyTier.DIAMOND));
        assertEquals(128, frogs.getLast().lotus(TrophyTier.BRONZE));
    }
}
