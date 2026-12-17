package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class PanesPatternsTest {
    @Test
    void onlyPanes() {
        for (var pattern : PanesPatterns.ALL) {
            assertTrue(pattern.examples().size() >= 2);
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
        }
        var title = PanesPatterns.TITLE.compiled();
        for (String suffix : List.of("", "!", " ", "! ")) {
            assertTrue(title.matcher("Correct all the panes" + suffix).matches());
        }
        for (String other : List.of("Click in order!", "What starts with: 'S'?", "Select all the RED items!")) {
            assertFalse(title.matcher(other).matches());
        }
    }
}
