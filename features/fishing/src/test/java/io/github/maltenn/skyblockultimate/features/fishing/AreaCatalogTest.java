package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class AreaCatalogTest {
    @Test
    void referencesAndChances() {
        assertEquals(11, AreaCatalog.ALL.size());
        assertEquals(List.of("puddle_jumper", "frog_prince"), AreaCatalog.byKey("lotus").tracked());
        assertEquals(List.of("silkbreeze", "giant_isopod"), AreaCatalog.byKey("torrhus").tracked());
        // Each rare belongs to the creatures of that water, so a wrong key cannot hide in the table.
        for (String key : AreaCatalog.byKey("lotus").tracked()) {
            assertEquals("atoll", SeaCreatureCatalog.byKey(key).orElseThrow().category());
        }
        for (String key : AreaCatalog.byKey("torrhus").tracked()) {
            assertEquals("canyon", SeaCreatureCatalog.byKey(key).orElseThrow().category());
        }
        assertFalse(AreaCatalog.byKey("crimson").drops().isEmpty());
        for (var area : AreaCatalog.ALL) {
            for (String key : area.tracked()) assertTrue(SeaCreatureCatalog.byKey(key).isPresent());
            for (var drop : area.drops()) {
                assertSame(area, AreaCatalog.byKey(drop.area()));
                assertTrue(drop.source().equals("*") || area.tracked().contains(drop.source()));
                assertTrue(drop.chance() == -1 || drop.chance() >= 0 && drop.chance() <= 100);
            }
        }
    }

    /** Patch 0.27.3 (2026-11-17) raised these, and shards left the drop tables in April 2026. */
    @Test
    void chancesOfTheCurrentPatch() {
        var chances = AreaCatalog.ALL.stream().flatMap(area -> area.drops().stream())
                .collect(java.util.stream.Collectors.toMap(AreaCatalog.Drop::item, AreaCatalog.Drop::chance, Math::max));
        assertEquals(1.25, chances.get("Radioactive Vial"));
        assertEquals(0.3, chances.get("Scuttler Shell"));
        assertEquals(2, chances.get("Chain of the End Times"));
        assertEquals(1.5, chances.get("Brimstone Handle"));
        assertEquals(2.5, chances.get("Bobbin' Scriptures"));
        assertEquals(2.5, chances.get("Isopod Husk"));
        assertEquals(1, chances.get("Prince's Crown Jewel"));
        assertTrue(chances.keySet().stream().noneMatch(item -> item.endsWith(" Shard")));
    }
}
