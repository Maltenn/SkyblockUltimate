package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.BoxPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import org.junit.jupiter.api.Test;

class BoxPatternsTest {
    @Test void examplesAndGroups() {
        for (var pattern : ALL) {
            assertTrue(pattern.examples().size() >= 2);
            for (var line : pattern.examples()) assertTrue(matches(pattern, line));
        }
        assertNull(group(TITLE, "Hunting Box", "page"));
        for (var title : List.of("[2/3] Hunting Box", "Hunting Box (2/3)")) {
            assertEquals("2", group(TITLE, title, "page"));
            assertEquals("3", group(TITLE, title, "pages"));
        }
        assertEquals("1,200", group(OWNED, "Owned: 1,200 Shards", "count"));
        assertEquals("1", group(OWNED, "Owned: 1 Shard", "count"));
        assertEquals("level up", group(SYPHON, "Syphon 4 more Shards to level up!", "goal"));
        assertEquals("unlock", group(SYPHON, "Syphon 1 more shard to unlock!", "goal"));
        assertEquals("IX", group(ATTRIBUTE, "Reeling IX [Fishing]", "level"));
        assertNull(group(ATTRIBUTE, "Reeling (Fishing)", "level"));
        for (var line : List.of("Moss: Hunting Box", "Bazaar ➜ Shards", "Stored: 25/100"))
            for (var pattern : ALL) assertFalse(matches(pattern, line), pattern.key().toString());
    }

    private boolean matches(TextPattern pattern, String line) {
        return pattern.compiled().matcher(line).matches();
    }

    private String group(TextPattern pattern, String line, String group) {
        var matcher = pattern.compiled().matcher(line);
        assertTrue(matcher.matches(), line);
        return matcher.group(group);
    }
}
