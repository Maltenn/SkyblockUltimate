package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class SafariPatternsTest {
    @Test void wholeLines() {
        for (var pattern : SafariPatterns.ALL) {
            for (String example : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(example).matches(), example);
                assertFalse(pattern.compiled().matcher(example + "! extra").matches());
                assertFalse(pattern.compiled().matcher("other " + example).matches());
                if (pattern.anchor().isPresent()) {
                    assertTrue(pattern.compiled().matcher("\uF021 " + example.substring(0, example.length()-1)).matches());
                }
            }
        }
        assertFalse(SafariPatterns.HIDING.compiled().matcher("[NPC] Hideyho: No peeking!").matches());
        assertFalse(SafariPatterns.CAPTURED.compiled().matcher("Captured Mobs:").matches());
    }

    @Test void glyphAndName() {
        var pattern = SafariPatterns.TAG.compiled();
        var tag = pattern.matcher("\uF8FF sparkling Mantis Shrimp");
        assertTrue(tag.matches());
        assertEquals("sparkling", tag.group("sparkling"));
        assertEquals("Mantis Shrimp", tag.group("name"));
        assertTrue(pattern.matcher("\uE001 O’Neil's A-2 & Co.").matches());
        assertFalse(pattern.matcher("Strongarm").matches());
        assertFalse(pattern.matcher("\uE087 " + "x".repeat(41)).matches());
    }
}
