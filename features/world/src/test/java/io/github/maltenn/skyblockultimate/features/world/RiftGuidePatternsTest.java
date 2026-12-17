package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.RiftGuidePatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class RiftGuidePatternsTest {
    @Test
    void examplesAndTitles() {
        for (var pattern : ALL) {
            assertTrue(pattern.examples().size() >= 2);
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches(), example);
        }
        for (String title : List.of("Bazaar", "SkyBlock Menu", "SOUL! You unlocked an Enigma Soul!",
                "Visit the Rift Guide!", "Wyld Woods ➜ Enigma Souls"))
            assertFalse(TITLE.compiled().matcher(title).matches());
        for (String title : List.of("Rift Guide ➜ First Steps", "First Steps ➜ Rift Guide")) {
            var match = TITLE.compiled().matcher(title);
            assertTrue(match.matches());
            assertEquals("First Steps", match.group("category"));
        }
    }

    @Test
    void statusesAndCounts() {
        for (String line : MISSING.examples()) assertFalse(DONE.compiled().matcher(line).matches());
        for (String line : DONE.examples()) assertFalse(MISSING.compiled().matcher(line).matches());
        var count = PROGRESS.compiled().matcher("Progress: 4 / 8");
        assertTrue(count.matches());
        assertEquals("4", count.group("done"));
        assertEquals("8", count.group("total"));
        var percent = PROGRESS.compiled().matcher("50%");
        assertTrue(percent.matches());
        assertEquals("50", percent.group("percent"));
    }
}
