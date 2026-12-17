package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SackContentPatternsTest {
    @Test
    void examplesAndBoundaries() {
        for (var pattern : SackContentPatterns.ALL) {
            assertTrue(pattern.examples().size() >= 2);
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches(), example);
        }
        var title = SackContentPatterns.SACK.compiled();
        assertFalse(title.matcher("Sacks").matches());
        assertFalse(title.matcher("Sack of Sacks").matches());
        assertFalse(SackContentPatterns.HUB.compiled().matcher("Large Mining Sack").matches());
        var page = title.matcher("Fishing Sack (1/2)");
        assertTrue(page.matches());
        assertEquals("Fishing Sack", page.group("sack"));
        assertEquals("1", page.group("page"));
        assertEquals("2", page.group("pages"));
        var stored = SackContentPatterns.STORED.compiled();
        assertTrue(stored.matcher("Stored: 0/20160").matches());
        assertFalse(stored.matcher("Stored: lots").matches());
        assertFalse(stored.matcher("Player: Stored: 17/20.1k").matches());
    }
}
