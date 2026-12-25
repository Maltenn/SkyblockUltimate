package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class LividPatternsTest {
    @Test
    void examplesAndBoundaries() {
        for (var pattern : LividPatterns.ALL) {
            for (String line : pattern.examples()) assertTrue(pattern.compiled().matcher(line).matches(), line);
        }
        var tag = LividPatterns.TAG.compiled();
        for (String line : List.of("Livid", "﴾ Livid ﴿", "Livid 7M❤", "Livid 7M\uE010", "[Livid 6.1M/7M❤]")) {
            assertTrue(tag.matcher(line).matches(), line);
        }
        for (String line : List.of("Livid Dagger", "☠ Livid 7M❤", "✯ Livid 7M❤", "Bob: Livid")) {
            assertFalse(tag.matcher(line).matches(), line);
        }
        for (var pattern : List.of(LividPatterns.WRONG, LividPatterns.FOUND)) {
            String example = pattern.examples().getFirst();
            var match = pattern.compiled().matcher(example);
            assertTrue(match.matches());
            assertEquals(example.split(" ")[1], match.group("name"));
            assertFalse(pattern.compiled().matcher("Bob: " + example).find());
        }
    }
}
