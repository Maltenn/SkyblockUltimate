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
        // The Critter Safari is an island of its own, its warp lands at the entrance in the canyon.
        assertTrue(list.on("safari").isEmpty());
        assertEquals("safari", list.towards("safari").getFirst().id());
        assertEquals(list.on("hub"), list.towards("hub"));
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
        assertFalse(list.resolve("Castle").orElseThrow().common());
        assertTrue(list.resolve("cn").orElseThrow().common());
        assertEquals("the_park", list.resolve("soul_cave").orElseThrow().island());
        assertEquals("lotus", list.on("lotus_atoll").getFirst().id());
        assertEquals("torrhus", list.on("foraging_3").getFirst().id());
        Map.of("hub", "hub", "castle", "hub", "forge", "dwarven_mines", "nucleus", "crystal_hollows",
                "smold", "crimson_isle", "garden", "garden").forEach((id, island) ->
                assertEquals(island, list.resolve(id).orElseThrow().island()));
        // As the Fast Travel menu writes them (recording 2026-12-14-menus); saved landings may have the older words.
        assertEquals(list.resolve("golem"), list.resolve("gold"));
        assertEquals("golem", list.on("mining_1").getFirst().id());
        assertEquals(list.resolve("moonglade"), list.resolve("galatea"));
    }

    /** Guide islands-and-travel-scrolls.md: ten Epic scrolls, three Bingo warps, four cave drops. */
    @Test
    void scrollsMostPlayersDoNotHave() {
        var kinds = new java.util.TreeMap<String, java.util.Set<String>>();
        for (var row : WarpList.BUNDLED.all())
            if (!row.common()) kinds.computeIfAbsent(row.scroll(), k -> new java.util.TreeSet<>()).add(row.id());
        assertEquals(Map.of(
                "epic", java.util.Set.of("castle", "crypt", "da", "jungle", "top", "arachne", "drag", "void", "smold", "kuudra"),
                "bingo", java.util.Set.of("wasteland", "scarleton", "dragontail"),
                "drop", java.util.Set.of("howl", "soul", "spirit", "restless")), kinds);
        // The first warp of an island is the fallback when no landing is known: never one of these.
        for (var row : WarpList.BUNDLED.all()) assertTrue(WarpList.BUNDLED.on(row.island()).getFirst().common());
    }
}
