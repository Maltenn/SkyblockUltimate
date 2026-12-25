package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

class ShardCatalogTest {
    private static List<String> from(String name, String island) {
        return ShardCatalog.byName(name).orElseThrow().from(island).stream()
                .map(source -> source.who() + "|" + source.place() + "|" + source.more()).toList();
    }

    @Test void everyShardOfTheMenuOnceAndItsLicence() throws IOException {
        assertEquals(326, ShardCatalog.all().size());
        var attributes = new HashSet<String>();
        for (var shard : ShardCatalog.all()) {
            assertTrue(attributes.add(shard.attribute()), shard.attribute());
            assertSame(shard, ShardCatalog.byId(shard.id()).orElseThrow());
            assertTrue(shard.code().matches("[CUREL][0-9]{1,3}"), shard.code());
            assertTrue(shard.fromNothing().orElse(0) >= 24, shard.name());
        }
        try (var notice = ShardCatalog.class.getResourceAsStream("/data/foraging/shards.LICENSE.txt")) {
            String text = new String(notice.readAllBytes(), StandardCharsets.UTF_8);
            for (String part : List.of("NotEnoughUpdates/NotEnoughUpdates-REPO", "MIT License", "Copyright (c) 2020 Moulberry")) {
                assertTrue(text.contains(part), part);
            }
            assertTrue(text.matches("(?s).*commit [0-9a-f]{40},.*"), "the commit the drops come from");
        }
        long known = ShardCatalog.all().stream().filter(shard -> !shard.sources().isEmpty()).count();
        assertTrue(known >= 175, "152 drops and the Safari: " + known);
    }

    @Test void theHuntingLevelOfARarity() {
        var levels = new TreeMap<Integer, Integer>();
        for (var shard : ShardCatalog.all()) levels.merge(shard.hunting(), 1, Integer::sum);
        assertEquals(Set.of(0, 5, 10, 15, 20), levels.keySet());
        assertEquals(34, ShardCatalog.all().stream().filter(ShardCatalog.Shard::open).count());
        assertEquals(20, ShardCatalog.byName("Molthorn").orElseThrow().hunting());
        assertEquals(0, ShardCatalog.byName("Tempest").orElseThrow().hunting());
        assertEquals(0, ShardCatalog.byName("Grove").orElseThrow().hunting());
    }

    @Test void namesWithAndWithoutTheWordAndByAttribute() {
        assertEquals("SHARD_CINDER_BAT", ShardCatalog.byName("cinderbat shard").orElseThrow().id());
        assertEquals("Molthorn", ShardCatalog.byAttribute("Almighty Echo").orElseThrow().name());
        assertEquals(24, ShardCatalog.byName("Molthorn").orElseThrow().fromNothing().orElseThrow());
        assertTrue(ShardCatalog.byName("Shard").isEmpty());
        assertTrue(ShardCatalog.byName("SkyBlock Menu").isEmpty());
    }

    @Test void whoDropsItAndWhatThatNeeds() {
        assertEquals(List.of("Loch Emperor|Galatea|Fishing 20"), from("Loch Emperor", ""));
        assertEquals(List.of("Revenant Horror III+|Hub|1% chance"), from("Revenant", ""), "the lowest tier stands for the others");
        // The old data names Alligator's attribute for both.
        assertEquals(List.of("Titanoboa|Backwater Bayou|Fishing 30"), from("Titanoboa", ""));
        assertEquals(List.of("Alligator|Backwater Bayou|Fishing 10"), from("Alligator", ""));
        assertEquals(List.of("Macaw|Safari, Forest|"), from("Macaw", ""));
        assertEquals(List.of(), from("Grove", ""), "nothing is claimed where nothing is known");
        assertTrue(ShardCatalog.rows("SHARD_GROVE", "hub", 3).isEmpty());
    }

    @Test void thisIslandComesFirst() {
        assertEquals("Fig Tree Gift", from("Hummingbird", "hub").getFirst().split("\\|")[0]);
        assertEquals("Helix Tree Gift", from("Hummingbird", "torrhus_canyon").getFirst().split("\\|")[0]);
        var rain = ShardCatalog.byName("Rain Slime").orElseThrow().sources().getFirst();
        assertTrue(rain.on("spiders_den"));
        assertFalse(rain.on(""));
        assertTrue(ShardCatalog.byName("Tank Zombie").orElseThrow().sources().getFirst().on("dungeon"));
        assertTrue(ShardCatalog.byName("Macaw").orElseThrow().sources().getFirst().on("safari"));
        var paragon = ShardCatalog.rows("SHARD_PARAGON", "hub", 3).toString();
        assertEquals(3, paragon.split("0.1% chance", -1).length - 1);
        assertTrue(paragon.contains("+2 more"), paragon);
    }
}
