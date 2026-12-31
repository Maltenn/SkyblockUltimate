package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** World's island chapters know what chat says of some sea creatures. Fishing has the whole list, and both must say the same. */
class ChapterCatchesTest {
    @Test
    void theLinesAreTheSameAsInFishing() throws IOException {
        Map<String, String> fishing = new HashMap<>();
        for (String line : lines("/data/fishing/sea_creatures.csv")) {
            String[] row = line.split(",", 6);
            if (row.length == 6) fishing.put(row[1], row[5].replace("\"", ""));
        }
        var ours = lines("/data/world/chapter_catches.tsv");
        assertTrue(ours.size() > 10);
        for (String line : ours.subList(1, ours.size())) {
            String[] row = line.split("\t");
            assertEquals(fishing.get(row[0]), row[1], row[0]);
        }
    }

    private static List<String> lines(String file) throws IOException {
        try (var in = ChapterCatchesTest.class.getResourceAsStream(file)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().filter(line -> !line.startsWith("#") && !line.isEmpty()).toList();
        }
    }
}
