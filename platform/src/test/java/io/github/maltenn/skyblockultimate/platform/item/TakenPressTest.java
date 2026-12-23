package io.github.maltenn.skyblockultimate.platform.item;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TakenPressTest {
    private final TakenPress presses = new TakenPress();

    @Test
    void theReleaseOfATakenPressIsTakenOnce() {
        assertFalse(presses.press(1, false));
        assertTrue(presses.release(3), "the other button");
        assertFalse(presses.release(1), "else the menu throws the carried stack");
        assertTrue(presses.release(1));
        assertTrue(presses.press(1, true));
        assertTrue(presses.release(1));
    }

    @Test
    void aReleaseThatNeverCameTakesNothingLater() {
        presses.press(1, false);
        presses.press(1, true);
        assertTrue(presses.release(1));
    }
}
