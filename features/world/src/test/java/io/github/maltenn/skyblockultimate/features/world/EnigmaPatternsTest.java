package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import java.util.List;

class EnigmaPatternsTest {
    @Test
    void examplesAndCaptures() {
        assertEquals(7, EnigmaPatterns.ALL.size());
        for (var pattern : EnigmaPatterns.ALL) {
            assertTrue(pattern.examples().size() >= 2);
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
        for (String line : EnigmaPatterns.DONE.examples()) assertFalse(EnigmaPatterns.MISSING.compiled().matcher(line).matches());
        for (String line : EnigmaPatterns.MISSING.examples()) assertFalse(EnigmaPatterns.DONE.compiled().matcher(line).matches());
    }

    @Test
    void ignoresUnrelatedChat() {
        for (var pattern : List.of(EnigmaPatterns.FOUND, EnigmaPatterns.COUNT, EnigmaPatterns.ALREADY)) {
            for (String line : List.of("THE RIFT IS COLLAPSING!", "+52 Motes", "Party > Alice: found a soul"))
                assertFalse(pattern.compiled().matcher(line).matches());
        }
    }
}
