package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class AliasDefaultsTest {
    @Test void bundledRows() {
        var lines = AliasDefaults.resource().lines().toList();
        assertEquals("name,command,not_on,note", lines.getFirst());
        assertEquals(73, AliasDefaults.ROWS.size());
        assertEquals(lines.size() - 1, AliasDefaults.ROWS.size());
        for (String line : lines.subList(1, lines.size())) {
            String[] fields = line.split(",", -1);
            assertEquals(4, fields.length);
            assertTrue(AliasBook.allowed(fields[0]), line);
            assertEquals("warp " + fields[0], fields[1]);
            assertEquals(fields[1], AliasDefaults.ROWS.get(fields[0]).command());
        }
        assertTrue(AliasDefaults.ROWS.get("jerry").excluded().contains("private_island"));
    }
}
