package io.github.maltenn.skyblockultimate.core.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ReleasesDataTest {
    private static final String ENTRY = """
            {"version":"0.3.0","channel":"Stable","minecraft":["26.4"],"date":"2026-12-20",
             "summary":"Garden fixes","future":"ignored"}
            """;

    private static GameData parse(GameData previous, String... files) {
        Map<String, JsonElement> data = new HashMap<>();
        data.put("datasets/islands/v1/i.json", JsonParser.parseString("""
                {"schema":1,"islands":[{"id":"hub","name":"Hub","modes":["hub"],"confirmed":true}]}
                """));
        data.put("datasets/patterns/v1/p.json", JsonParser.parseString("{\"schema\":1,\"overrides\":[]}"));
        data.put("datasets/killswitch/v1/k.json", JsonParser.parseString("{\"schema\":1,\"entries\":[]}"));
        data.put("datasets/notices/v1/n.json", JsonParser.parseString("{\"schema\":1,\"notices\":[]}"));
        for (int i = 0; i < files.length; i++) {
            data.put("datasets/releases/v1/" + i + ".json",
                    JsonParser.parseString("{\"schema\":1,\"releases\":[" + files[i] + "]}"));
        }
        return GameDataParser.parse(data, 2, GameData.Origin.DOWNLOAD, previous);
    }

    @Test
    void optionalAndBackwardCompatible() {
        GameData old = new GameData(0, GameData.Origin.BUNDLED, List.of(), List.of(), List.of(),
                List.of(), List.of(), Map.of());
        assertTrue(old.releases().isEmpty());
        GameData data = parse(old, ENTRY);
        assertEquals(Map.of(), data.problems());
        ModRelease release = data.releases().getFirst();
        assertEquals("0.3.0", release.version().toString());
        assertEquals(ModRelease.Channel.STABLE, release.channel());
        assertEquals(LocalDate.of(2026, 12, 20), release.date());
        assertEquals(List.of("26.4"), release.minecraft());
        assertEquals("Garden fixes", release.summary().orElseThrow());
        assertEquals(false, release.important());
        String changed = ENTRY.replace("\"future\"", "\"changes\":[\"One\",\"Two\"],\"future\"");
        assertEquals(List.of("Garden fixes", "One", "Two"), parse(old, changed).releases().getFirst().lines());
        for (String bad : List.of("https://example.org", "\u00a7aOne", "a".repeat(161))) {
            assertEquals(Set.of("releases"), parse(old, changed.replace("One", bad)).problems().keySet());
        }
        GameData absent = parse(data);
        assertTrue(absent.releases().isEmpty());
        assertTrue(absent.problems().isEmpty());
    }

    @Test
    void onlyBrokenDatasetFallsBack() {
        GameData good = parse(GameData.EMPTY, ENTRY);
        GameData previous = new GameData(1, GameData.Origin.CACHE, List.of(), List.of(), List.of(),
                List.of(), List.of(), good.releases(), Map.of());
        String many = IntStream.range(1, 101).mapToObj(i -> ENTRY.replace("0.3.0", "1.0." + i))
                .collect(Collectors.joining(","));
        for (String bad : List.of(ENTRY.replace("0.3.0", "1.2"), ENTRY.replace("Stable", "alpha"),
                ENTRY.replace("26.4", "26.x"), ENTRY.replace("\"26.4\"", "26.4"),
                ENTRY.replace("2026-12-20", "2026-02-30"), ENTRY.replace("Garden fixes", "https://example.org"),
                ENTRY.replace("Garden", "\u00a7a"), ENTRY.replace("Garden", "a".repeat(121)),
                ENTRY.replace("future", "important"), ENTRY, many)) {
            GameData next = parse(previous, ENTRY.replace("0.3.0", "v0.3.0"), bad);
            assertEquals(Set.of("releases"), next.problems().keySet());
            assertEquals(previous.releases(), next.releases());
            assertTrue(next.islandByMode("hub").isPresent());
        }
    }
}
