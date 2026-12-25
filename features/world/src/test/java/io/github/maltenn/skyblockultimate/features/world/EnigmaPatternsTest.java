package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import java.util.List;

class EnigmaPatternsTest {
    @Test
    void examplesAndCaptures() {
        assertEquals(8, EnigmaPatterns.ALL.size());
        for (var pattern : EnigmaPatterns.ALL) {
            // The last button has one fixed sentence.
            assertTrue(pattern.examples().size() >= (pattern == EnigmaPatterns.BUTTONS_DONE ? 1 : 2));
            for (String line : pattern.examples()) assertTrue(pattern.compiled().matcher(line).matches(), line);
        }
        var count = EnigmaPatterns.COUNT.compiled().matcher("You have found 12/60 Souls in the Rift Dimension!");
        assertTrue(count.matches());
        assertEquals("12", count.group("found"));
        assertEquals("60", count.group("total"));
        for (String line : EnigmaPatterns.ITEM.examples()) {
            var item = EnigmaPatterns.ITEM.compiled().matcher(line);
            assertTrue(item.matches());
            assertEquals(line.contains("Woods Flower Pot") ? "Woods Flower Pot" : "Tough Bark", item.group("name"));
        }
        for (String line : List.of("Go Back", "Close", "Tough Bark", "To Rift Guide ➜ Wyld Woods"))
            assertFalse(EnigmaPatterns.ITEM.compiled().matcher(line).matches(), line);
    }

    @Test
    void ignoresUnrelatedChat() {
        for (var pattern : List.of(EnigmaPatterns.FOUND, EnigmaPatterns.COUNT, EnigmaPatterns.ALREADY)) {
            for (String line : List.of("THE RIFT IS COLLAPSING!", "+52 Motes", "Party > Alice: found a soul"))
                assertFalse(pattern.compiled().matcher(line).matches());
        }
    }
}
