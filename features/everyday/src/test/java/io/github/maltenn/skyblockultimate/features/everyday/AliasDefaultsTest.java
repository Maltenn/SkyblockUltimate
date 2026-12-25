package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class AliasDefaultsTest {
    @Test void bundledRows() {
        var lines = AliasDefaults.resource().lines().toList();
        assertEquals("name,command,not_on,note", lines.getFirst());
        assertEquals(110, AliasDefaults.ROWS.size());
        assertEquals(lines.size() - 1 + 3, AliasDefaults.ROWS.size(), "the warps, and three for storage pages");
        for (String line : lines.subList(1, lines.size())) {
            String[] fields = line.split(",", -1);
            assertEquals(4, fields.length);
            assertTrue(AliasBook.allowed(fields[0]), line);
            assertEquals("warp " + fields[0], fields[1]);
            assertEquals(fields[1], AliasDefaults.ROWS.get(fields[0]).command());
        }
        // SkyHanni-REPO constants/Warps.json for the newest islands; lotus, torrhus, moonglade and golem are recorded.
        // soul, spirit and restless: docs/game/guides/islands-and-travel-scrolls.md.
        for (String name : List.of("atoll", "lotus", "torrhus", "canyon", "springs", "safari", "moonglade", "golem",
                "soul", "spirit", "restless")) {
            assertTrue(AliasDefaults.ROWS.containsKey(name), name);
        }
        assertTrue(AliasDefaults.ROWS.get("jerry").excluded().contains("private_island"));
    }
}
