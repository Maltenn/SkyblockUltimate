package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Map;
import org.junit.jupiter.api.Test;

class WarpListTest {
    @Test
    void namesAreUniqueAndResolveOnTheirOwnIsland() {
        var list = WarpList.BUNDLED;
        assertEquals(51, list.all().size());
        var names = new HashSet<String>();
        for (var row : list.all()) {
            assertTrue(names.add(row.id()));
            assertEquals(row, list.resolve(row.id()).orElseThrow());
            assertTrue(list.on(row.island()).contains(row));
            if (row.landing() != null) assertEquals(row.island(), row.landing().island());
            for (String alias : row.aliases()) {
                assertTrue(names.add(alias));
                assertEquals(row, list.resolve(alias).orElseThrow());
            }
        }
        // The live Fast Travel menu writes these.
        Map.of("golem", "gold_mine", "moonglade", "galatea", "torrhus", "torrhus_canyon", "lotus", "lotus_atoll",
                "nether", "crimson_isle",
                // Listed there as "Torrhus Canyon - Critter Safari Entrance", not on the Safari itself.
                "safari", "torrhus_canyon").forEach((id, island) ->
                assertEquals(island, list.resolve(id).orElseThrow().island()));
        assertEquals("torrhus", list.on("torrhus_canyon").getFirst().id());
        assertEquals("Critter Safari Entrance", list.resolve("safari").orElseThrow().name());
        assertEquals("Restless Cave", list.resolve("restless").orElseThrow().name());
        assertEquals(list.on("dwarven_mines"), list.on("mining_3"));
        assertEquals(45, list.all().stream().filter(row -> row.landing() != null).count());
        assertTrue(list.resolve("Castle").orElseThrow().epic());
        assertFalse(list.resolve("cn").orElseThrow().epic());
        Map.of("hub", "hub", "castle", "hub", "forge", "dwarven_mines", "nucleus", "crystal_hollows",
                "smold", "crimson_isle", "garden", "garden").forEach((id, island) ->
                assertEquals(island, list.resolve(id).orElseThrow().island()));
        // As the Fast Travel menu writes them (recording 2026-12-14-menus); saved landings may have the older words.
        assertEquals(list.resolve("golem"), list.resolve("gold"));
        assertEquals("golem", list.on("mining_1").getFirst().id());
        assertEquals(list.resolve("moonglade"), list.resolve("galatea"));
    }
}
