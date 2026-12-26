package io.github.maltenn.skyblockultimate.domain.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.data.IslandInfo;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class WarpCatalogTest {
    private static IslandInfo island(String id, String name, String warp) {
        return new IslandInfo(Id.of(id), name, List.of(id), List.of(), Optional.ofNullable(warp), true);
    }

    /** The islands whose warp or name changed on 2026-12-24, as the data repository has them. */
    private static final List<IslandInfo> NEW = List.of(island("gold_mine", "Golemforge", "golem"),
            island("galatea", "Galatea", "moonglade"), island("torrhus_canyon", "Torrhus Canyon", "torrhus"),
            island("crimson_isle", "Crimson Isle", "nether"), island("lotus_atoll", "Lotus Atoll", "lotus"),
            island("dark_auction", "Dark Auction", null));
    private static final List<IslandInfo> OLD = List.of(island("gold_mine", "Gold Mine", "gold"),
            island("galatea", "Galatea", "galatea"), island("crimson_isle", "Crimson Isle", "isle"));

    private static WarpCatalog find(List<WarpCatalog> rows, String word) {
        var found = rows.stream().filter(row -> row.warp().equals(word) || row.aliases().contains(word)).toList();
        assertEquals(1, found.size(), word + " in " + found);
        return found.getFirst();
    }

    @Test
    void theWordsOfTheFastTravelMenuAreKnown() {
        for (var data : List.of(List.<IslandInfo>of(), OLD, NEW)) {
            var rows = WarpCatalog.merge(data);
            assertEquals("gold_mine", find(rows, "golem").island());
            assertEquals(find(rows, "golem"), find(rows, "gold"));
            assertEquals("Golemforge Chapter 1", find(rows, "golem").requirement());
            assertEquals(data == OLD ? "Gold Mine" : "Golemforge", find(rows, "golem").name());
            assertEquals("galatea", find(rows, "moonglade").island());
            assertEquals(find(rows, "moonglade"), find(rows, "galatea"));
            assertEquals("crimson_isle", find(rows, "nether").island());
            assertEquals("hub", find(rows, "da").island());
            assertEquals("Hub", find(rows, "da").name());
            assertTrue(find(rows, "da").epic());
        }
        assertEquals(WarpCatalog.merge(List.of()), WarpCatalog.merge(NEW), "the mod and the data agree");
    }

    /** The ten Epic scrolls ask for MVP+; the wolf cave scrolls and the Howling Cave do not (guide islands-and-travel-scrolls.md). */
    @Test
    void epicScrollsAndNewPlaces() {
        var rows = WarpCatalog.merge(NEW);
        for (String word : List.of("da", "castle", "crypt", "jungle", "top", "arachne", "drag", "void", "smold", "kuudra"))
            assertTrue(find(rows, word).epic(), word);
        assertEquals(10, rows.stream().filter(WarpCatalog::epic).count());
        assertEquals("the_park", find(rows, "soul_cave").island());
        assertEquals("the_park", find(rows, "spirit").island());
        assertEquals("galatea", find(rows, "restless").island());
        assertEquals("torrhus_canyon", find(rows, "safari").island());
    }

    @Test
    void noWordLeadsToTwoPlaces() {
        var seen = new HashSet<String>();
        for (var row : WarpCatalog.merge(NEW)) {
            Stream.concat(Stream.of(row.warp()), row.aliases().stream()).forEach(word -> assertTrue(seen.add(word), word));
        }
        assertFalse(seen.contains(""));
    }

    /** Scrolls that only MVP+ can use, as their lore says. */
    @Test
    void epicScrollsAreMarked() {
        var rows = WarpCatalog.merge(NEW);
        for (String word : List.of("drag", "void", "smold", "kuudra", "top", "castle")) {
            assertTrue(find(rows, word).epic(), word);
        }
        for (String word : List.of("safari", "springs", "end", "nether")) assertFalse(find(rows, word).epic(), word);
        assertEquals("torrhus_canyon", find(rows, "safari").island());
    }

    private static List<String[]> rows(String file) throws IOException {
        Path root = Path.of("").toAbsolutePath();
        if (!Files.exists(root.resolve("features"))) root = root.getParent();
        return Files.readAllLines(root.resolve(file)).stream().filter(line -> !line.startsWith("#")).skip(1).map(line -> line.split(",", -1)).toList();
    }

    /**
     * Features cannot see this class and keep their own lists: the warps whose landing is learned (features/world)
     * and the short commands (features/everyday). A word one of them lacks is a warp that is completed and then not
     * learned, or learned and never offered.
     */
    @Test
    void theFeaturesKnowTheSameWords() throws IOException {
        Map<String, String> ours = new HashMap<>();
        for (var row : WarpCatalog.merge(List.of())) {
            Stream.concat(Stream.of(row.warp()), row.aliases().stream()).forEach(word -> ours.put(word, row.island()));
        }
        Map<String, String> world = new HashMap<>();
        for (String[] row : rows("features/world/src/main/resources/data/world/warps.csv")) {
            world.put(row[0], row[2]);
            for (String word : row[1].split(" ")) if (!word.isEmpty()) world.put(word, row[2]);
        }
        assertEquals(ours, world, "features/world warps.csv");
        Map<String, String> typed = new HashMap<>();
        for (String[] row : rows("features/everyday/src/main/resources/data/everyday/warp_aliases.csv")) {
            assertEquals("warp " + row[0], row[1]);
            typed.put(row[0], row[3]);
        }
        // /hub is the server's own command, so it needs no short form.
        typed.put("hub", "hub");
        assertEquals(ours, typed, "features/everyday warp_aliases.csv");
        assertEquals("dwarven_mines", ours.get("deeper"), "an old name of the Dwarven Mines, not of the Deep Caverns");
    }

    /** What a refused warp says (features/everyday) covers every word of a warp, and no word the server lacks. */
    @Test
    void theScrollsKnowTheSameWords() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        if (!Files.exists(root.resolve("features"))) root = root.getParent();
        var catalog = WarpCatalog.merge(List.of());
        var lines = Files.readAllLines(root.resolve("features/everyday/src/main/resources/data/everyday/warp_scrolls.csv"))
                .stream().filter(line -> !line.startsWith("#")).skip(1).toList();
        assertFalse(lines.isEmpty());
        for (String line : lines) {
            String[] row = line.split("[|]", -1);
            var words = List.of(row[0].split(" "));
            var warp = find(catalog, words.getFirst());
            var known = new HashSet<>(warp.aliases());
            known.add(warp.warp());
            assertEquals(known, new HashSet<>(words), line);
            assertEquals(warp.epic(), row[4].equals("MVP+"), line);
        }
    }

    /** The picture of the islands ({@code /sbu warps}) has every warp once, on its own island. */
    @Test
    void thePictureKnowsTheSameWords() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        if (!Files.exists(root.resolve("features"))) root = root.getParent();
        Map<String, String> ours = new HashMap<>();
        var catalog = WarpCatalog.merge(List.of());
        for (var row : catalog) {
            Stream.concat(Stream.of(row.warp()), row.aliases().stream()).forEach(word -> ours.put(word, row.island()));
        }
        Map<String, String> drawn = new HashMap<>();
        String island = "";
        for (String line : Files.readAllLines(root.resolve("features/everyday/src/main/resources/data/everyday/warp_screen.csv"))) {
            if (line.startsWith("#")) continue;
            String[] row = line.split("[|]", -1);
            if (row[0].equals("island")) {
                assertEquals(5, row.length, line);
                island = row[2];
                continue;
            }
            assertEquals(6, row.length, line);
            var words = List.of(row[1].split(" "));
            var warp = find(catalog, words.getFirst());
            var known = new HashSet<>(warp.aliases());
            known.add(warp.warp());
            assertEquals(known, new HashSet<>(words), line);
            assertEquals(warp.requirement().contains("Bingo"), row[5].equals("bingo"), line);
            for (String word : words) assertEquals(null, drawn.put(word, island), word + " stands there twice");
        }
        assertEquals(ours, drawn);
    }
}
