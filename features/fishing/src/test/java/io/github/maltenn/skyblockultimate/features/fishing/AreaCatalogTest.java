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
}
