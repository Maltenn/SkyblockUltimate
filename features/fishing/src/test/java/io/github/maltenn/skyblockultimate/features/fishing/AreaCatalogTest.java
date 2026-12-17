package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class AreaCatalogTest {
    @Test
    void referencesAndChances() {
        assertEquals(10, AreaCatalog.ALL.size());
        assertTrue(AreaCatalog.byKey("lotus").tracked().isEmpty());
        assertTrue(AreaCatalog.byKey("torrhus").tracked().isEmpty());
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
