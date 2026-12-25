package io.github.maltenn.skyblockultimate.features.world.fairy;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

class FairySoulDataTest {
    static final FairySoulData DATA = FairySoulData.load("/data/world/fairy_fixture.json");

    @Test void modesAndInvalidRows() {
        assertEquals(4, DATA.skipped());
        assertEquals(3, DATA.on("hub").size());
        assertEquals(1, DATA.on("jerrys_workshop").size());
        assertEquals(1, DATA.on("the_rift").size());
        assertEquals("Made-up positions for tests", DATA.notice());
        assertEquals("fixture", DATA.revision());
        assertEquals(5, DATA.max());
        assertEquals(FairySoulData.EMPTY, FairySoulData.load("/absent.json"));
    }

    /** The bundled file. Its counts per island equal those of docs/game/guides/fairy-souls.md and SkyHanni-REPO's graphs. */
    @Test void bundledListByLiveMode() throws Exception {
        var data = FairySoulData.bundled().join();
        assertEquals(0, data.skipped(), "no malformed or doubled position");
        assertEquals(278, data.size());
        // Our guide is newer than NEU here (OURS in tools/fairysouls/build_fairy_souls.py).
        assertTrue(data.on("the_park").contains(new FairySoulData.Pos(-475, 100, -65)));
        assertEquals(295, data.max());
        var modes = Map.ofEntries(Map.entry("hub", 81), Map.entry("farming_1", 20), Map.entry("mining_1", 15),
                Map.entry("mining_2", 22), Map.entry("mining_3", 15), Map.entry("combat_1", 19), Map.entry("combat_3", 12),
                Map.entry("crimson_isle", 29), Map.entry("foraging_1", 12), Map.entry("foraging_2", 13),
                Map.entry("foraging_3", 12), Map.entry("safari", 4), Map.entry("fishing_1", 5),
                Map.entry("lotus_atoll", 6), Map.entry("rift", 1), Map.entry("winter", 5), Map.entry("dungeon_hub", 7));
        var expected = new TreeMap<String, Integer>();
        modes.forEach((mode, count) -> expected.put(Islands.id(mode), count));
        var counts = new TreeMap<String, Integer>();
        data.islands().forEach((id, points) -> counts.put(id, points.size()));
        assertEquals(expected, counts);
        counts.keySet().forEach(id -> assertNotEquals(id, GuideMenuRead.name(id), "an island with a name"));
        for (String part : new String[] {"NotEnoughUpdates-REPO", "https://github.com/", "constants/fairy_souls.json",
                data.revision(), "MIT License", "Copyright (c) 2020 Moulberry", "Changed:"})
            assertTrue(data.notice().contains(part), part);
        try (var licence = FairySoulData.class.getResourceAsStream("/data/world/fairy_souls.LICENSE.txt")) {
            String text = new String(licence.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(text.contains("Copyright (c) 2020 Moulberry") && text.contains("Permission is hereby granted"));
        }
    }
}
