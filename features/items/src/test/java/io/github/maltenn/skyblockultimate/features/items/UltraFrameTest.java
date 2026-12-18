package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.UltraFrame.Phase.*;

import java.util.*;
import org.junit.jupiter.api.Test;

import static io.github.maltenn.skyblockultimate.features.items.ChronoFrameTest.*;

class UltraFrameTest {
    @Test void nameOnlyAndTimerWins() {
        var watch = item(3, "paper", "Remember the pattern!", false);
        var one = item(53, "book", "1", true);
        var two = item(0, "stone", "2", false);
        var frame = UltraFrame.read(menu(one, two, item(50, "stone", "Timer: 3s", false), watch));
        assertEquals(REPEAT, frame.phase());
        assertEquals(Map.of(1, 53, 2, 0), frame.numbers());
        assertFalse(frame.clash());
        assertTrue(UltraFrame.read(menu(one, item(10, "stone", "1", false))).clash());
        assertEquals(WATCH, UltraFrame.read(menu(watch)).phase());
        assertEquals(NONE, UltraFrame.read(menu(one)).phase());
    }
}
