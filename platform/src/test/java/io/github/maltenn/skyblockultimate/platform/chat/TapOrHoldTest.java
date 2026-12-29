package io.github.maltenn.skyblockultimate.platform.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.platform.chat.TapOrHold.Press;
import org.junit.jupiter.api.Test;

class TapOrHoldTest {
    private final TapOrHold key = new TapOrHold();

    @Test
    void aShortPressIsATapWhenItIsLetGo() {
        assertEquals(Press.NONE, key.tick(true, true, false));
        assertEquals(Press.NONE, key.tick(false, true, false));
        assertEquals(Press.TAP, key.tick(false, false, false));
        assertEquals(Press.NONE, key.tick(false, false, false));
    }

    @Test
    void aPressWithinOneTickIsATapToo() {
        assertEquals(Press.TAP, key.tick(true, false, false));
    }

    @Test
    void aLongPressIsOneHoldAndNoTap() {
        key.tick(true, true, false);
        for (int i = 2; i < TapOrHold.HOLD_TICKS; i++) assertEquals(Press.NONE, key.tick(false, true, false));
        assertEquals(Press.HOLD, key.tick(false, true, false));
        for (int i = 0; i < 30; i++) assertEquals(Press.NONE, key.tick(false, true, false));
        assertEquals(Press.NONE, key.tick(false, false, false));
    }

    @Test
    void aScreenEndsThePress() {
        key.tick(true, true, false);
        assertEquals(Press.NONE, key.tick(false, true, true));
        assertEquals(Press.NONE, key.tick(false, false, false));
    }
}
