package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.hud.VanillaMoves;
import org.junit.jupiter.api.Test;

class ActionBarStyleTest {
    @Test
    void theTextStandsRightOfAChatThatReachesIt() {
        // 480 x 270: a text of 148 with its padding starts at 160.
        assertEquals(0, ActionBarStyle.room(null, 480, 270, 148, null));
        assertEquals(0, ActionBarStyle.room(new Rect(0, 150, 120, 80), 480, 270, 148, null));
        assertEquals(44, ActionBarStyle.room(new Rect(0, 150, 200, 80), 480, 270, 148, null));
        assertEquals(0, ActionBarStyle.room(new Rect(0, 215, 200, 20), 480, 270, 148, null), "a chat below it");
        assertEquals(156, ActionBarStyle.room(new Rect(0, 150, 400, 80), 480, 270, 148, null), "never off the screen");
    }

    /** The chat was compared with the game's place, so a moved text was pushed off the screen by a chat far from it. */
    @Test
    void aMovedTextStepsAsideOnlyForAChatWhereItStands() {
        Rect chat = new Rect(0, 150, 200, 80);
        Rect home = new Rect(149, 198, 182, 9);
        var corner = new VanillaMoves.Move(home, new Rect(298, 20, 182, 9), 1);
        assertEquals(0, ActionBarStyle.room(chat, 480, 270, 148, corner), "top right, far from the chat");
        var right = new VanillaMoves.Move(home, new Rect(298, 198, 182, 9), 1);
        assertEquals(0, ActionBarStyle.room(chat, 480, 270, 148, right), "right of the chat already");
        var up = new VanillaMoves.Move(home, new Rect(149, 188, 182, 9), 1);
        assertEquals(44, ActionBarStyle.room(chat, 480, 270, 148, up), "still at the chat");
        // Half as large around the same middle: from 200 to 280, four pixels to go, and eight in its own.
        var small = new VanillaMoves.Move(home, new Rect(194.5f, 198, 91, 4.5f), 0.5f);
        assertEquals(8, ActionBarStyle.room(chat, 480, 270, 148, small));
    }
}
