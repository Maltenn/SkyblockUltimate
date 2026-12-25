package io.github.maltenn.skyblockultimate.platform.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The check is the guard's own rule: it stops a click and lets the next one through once. */
class UsePressTest {
    private final UsePress press = new UsePress();
    private boolean confirmable;
    private int asked;

    private boolean guard() {
        asked++;
        confirmable = !confirmable;
        return !confirmable;
    }

    @Test
    void aConfirmedClickAtABlockUsesTheItem() {
        assertFalse(press.block(10, 0, this::guard));
        press.released();
        assertTrue(press.block(20, 0, this::guard));
        assertTrue(press.item(20, 0, this::guard), "the item call of the same click");
        assertEquals(2, asked);
    }

    @Test
    void oneConfirmationIsOneUse() {
        press.block(10, 0, this::guard);
        press.released();
        assertTrue(press.block(20, 0, this::guard));
        assertTrue(press.item(20, 0, this::guard));
        assertFalse(press.item(20, 0, this::guard), "a second use in the same tick");
        press.released();
        assertTrue(press.block(30, 0, this::guard));
        assertFalse(press.item(34, 0, this::guard), "the held key four ticks later, now at the air");
    }

    @Test
    void theOtherHandIsAskedForItself() {
        press.block(10, 0, this::guard);
        press.released();
        assertTrue(press.block(20, 0, this::guard));
        assertFalse(press.item(20, 1, this::guard));
    }

    @Test
    void aStoppedClickStaysStoppedUntilTheKeyIsReleased() {
        assertFalse(press.item(10, 0, this::guard));
        assertFalse(press.block(14, 0, this::guard));
        assertFalse(press.item(14, 0, this::guard));
        assertEquals(1, asked);
        press.released();
        assertTrue(press.item(20, 0, this::guard));
    }
}
