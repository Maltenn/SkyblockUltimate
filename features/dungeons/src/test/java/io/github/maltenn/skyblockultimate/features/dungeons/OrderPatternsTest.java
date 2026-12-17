package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class OrderPatternsTest {
    @Test
    void examplesAndOtherTerminals() {
        for (var pattern : OrderPatterns.ALL) {
            assertTrue(pattern.examples().size() >= 2);
            for (String title : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(title).matches(), title);
            }
        }
        for (String title : List.of("What starts with: 'S'?", "Click the button on time!", "Correct all the panes!")) {
            assertFalse(OrderPatterns.TITLE.compiled().matcher(title).matches(), title);
        }
    }
}
