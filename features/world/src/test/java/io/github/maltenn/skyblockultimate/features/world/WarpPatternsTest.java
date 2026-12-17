package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WarpPatternsTest {
    @Test
    void examplesAndBoundaries() {
        for (var pattern : WarpPatterns.ALL) {
            assertTrue(pattern.examples().size() >= 2);
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
        }
        assertTrue(WarpPatterns.MENU_TITLE.compiled().matcher("fast travel").matches());
        assertTrue(WarpPatterns.MENU_TITLE.compiled().matcher("Jerry's Workshop (Winter) Warps").matches());
        var title = WarpPatterns.MENU_TITLE.compiled().matcher("Spider's Den Warps");
        assertTrue(title.matches());
        assertEquals("Spider's Den", title.group("island"));
        var command = WarpPatterns.MENU_COMMAND.compiled().matcher("Travel with /warp cn!");
        assertTrue(command.matches());
        assertEquals("cn", command.group("id"));
        assertTrue(WarpPatterns.MENU_LOCKED.compiled().matcher("Warp not unlocked!").matches());
        assertFalse(WarpPatterns.MENU_TITLE.compiled().matcher("Warp Settings").matches());
        assertFalse(WarpPatterns.MENU_COMMAND.compiled().matcher("Click to warp!").matches());
        assertFalse(WarpPatterns.MENU_LOCKED.compiled().matcher("Warp unlocked!").matches());
        assertFalse(WarpPatterns.LOCKED.compiled().matcher("Party > Alice: Warp not unlocked!").matches());
    }
}
