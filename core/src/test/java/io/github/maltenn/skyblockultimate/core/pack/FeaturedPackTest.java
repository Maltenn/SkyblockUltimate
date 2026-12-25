package io.github.maltenn.skyblockultimate.core.pack;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.core.data.GameData;
import io.github.maltenn.skyblockultimate.core.data.GameDataParser;
import io.github.maltenn.skyblockultimate.core.data.ModVersion;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Featured packs as they come with the live data, and the samples until then. */
class FeaturedPackTest {
    private static final ModVersion NOW = ModVersion.parse("0.1.0");

    private static GameData data(String packs) {
        return GameDataParser.parse(Map.of("datasets/packs/v1/featured.json", JsonParser.parseString("{\"schema\": 1, \"packs\": [" + packs + "]}")),
                3, GameData.Origin.DOWNLOAD, GameData.EMPTY);
    }

    private static String pack(String id, String more) {
        return "{\"id\": \"" + id + "\", \"name\": \"One\", \"by\": \"Somebody\", \"activity\": \"Mining\", \"updated\": \"2026-12-25\", "
                + more + "\"pack\": {\"settings\": {\"garden.pests.at\": 6}}}";
    }

    @Test
    void readsOnesWithoutTheirFormat() {
        var pack = data(pack("one", "\"partner\": true, ")).packs().getFirst();
        assertEquals("By Somebody \u00b7 Mining \u00b7 Partner", pack.line());
        assertEquals(1, pack.content().pack().size(Pack.Part.SETTINGS));
    }

    @Test
    void refusesWhatHasNoPlaceThere() {
        for (String bad : List.of(pack("import", ""), pack("Two Words", ""), pack("one", "") + ", " + pack("one", ""),
                pack("one", "\"partner\": \"yes\", "), pack("one", "").replace("Somebody", "visit evil.com"),
                pack("one", "").replace("\"settings\": {\"garden.pests.at\": 6}", ""),
                pack("one", "").replace("6}", "\"" + "x".repeat(70_000) + "\"}"))) {
            var read = data(bad);
            assertEquals(List.of(), read.packs(), bad.substring(0, Math.min(200, bad.length())));
            assertTrue(read.problems().containsKey("packs"));
        }
    }

    @Test
    void samplesOnlyUntilThereIsARealOne() {
        assertEquals(3, FeaturedPack.shown(GameData.EMPTY, NOW).size());
        assertTrue(FeaturedPack.samples().stream().allMatch(p -> p.sample() && p.by().equals("Skyblock Ultimate")));
        assertEquals(List.of("one"), FeaturedPack.shown(data(pack("one", "")), NOW).stream().map(FeaturedPack::id).toList());
        // One that needs a later version is none for this one.
        assertEquals(3, FeaturedPack.shown(data(pack("one", "\"modVersions\": {\"since\": \"9.0.0\"}, ")), NOW).size());
    }
}
