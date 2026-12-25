package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import org.junit.jupiter.api.Test;

class ActionBarStyleTest {
    @Test
    void theTextStandsRightOfAChatThatReachesIt() {
        // 480 x 270: a text of 148 with its padding starts at 160.
        assertEquals(0, ActionBarStyle.room(null, 480, 270, 148));
        assertEquals(0, ActionBarStyle.room(new Rect(0, 150, 120, 80), 480, 270, 148));
        assertEquals(44, ActionBarStyle.room(new Rect(0, 150, 200, 80), 480, 270, 148));
        assertEquals(0, ActionBarStyle.room(new Rect(0, 215, 200, 20), 480, 270, 148), "a chat below it");
        assertEquals(156, ActionBarStyle.room(new Rect(0, 150, 400, 80), 480, 270, 148), "never off the screen");
    }
}
