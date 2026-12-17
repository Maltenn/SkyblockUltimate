package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class InfoPatternsTest {
    @Test
    void examplesAndGroups() {
        for (var pattern : InfoPatterns.ALL) {
            assertTrue(pattern.examples().size() >= 3);
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
        }
        var tag = InfoPatterns.TAG.compiled().matcher("[Lv300] ✿ Empyrean King Minos 12M/50M❤ ★");
        assertTrue(tag.matches());
        assertEquals("300", tag.group("level"));
        assertEquals("Empyrean King Minos", tag.group("name"));
        assertEquals(" ★", tag.group("after"));
        assertTrue(InfoPatterns.TAG.compiled().matcher("Sphinx 5M/20M❤").matches());
        var hits = InfoPatterns.HITS.compiled().matcher("King Minos 67 Hits");
        assertTrue(hits.matches());
        assertEquals("King Minos", hits.group("name"));
        assertTrue(hits.reset("42 Hits").matches());
        assertNull(hits.group("name"));
    }

    @Test
    void unrelatedNames() {
        for (String line : List.of("Zombie", "Auction Master", "✧1,250,000✧", "[Lv2] Jerry 5 Hits"))
            assertFalse(InfoPatterns.TAG.compiled().matcher(line).matches(), line);
    }
}
