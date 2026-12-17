package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class ColorPatternsTest {
    @Test
    void examplesAndOtherMenus() {
        for (var pattern : ColorPatterns.ALL) {
            for (String example : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(example).matches(), example);
            }
            for (String title : List.of("What starts with: 'S'?", "Click in order!", "Correct all the panes!",
                    "Click the button on time!", "Select all the Red items!", "Select all the LIGHT  BLUE items!")) {
                assertFalse(pattern.compiled().matcher(title).matches(), title);
            }
        }
        var match = ColorPatterns.SELECT.compiled().matcher("Select all the LIGHT BLUE items  ");
        assertTrue(match.matches());
        assertEquals("LIGHT BLUE", match.group("colour"));
    }
}
