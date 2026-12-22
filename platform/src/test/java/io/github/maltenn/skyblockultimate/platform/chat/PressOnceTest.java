package io.github.maltenn.skyblockultimate.platform.chat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PressOnceTest {
    private final PressOnce key = new PressOnce();

    @Test
    void repeatsAreOnePress() {
        assertTrue(key.fresh(true, false, () -> true));
        assertFalse(key.fresh(true, false, () -> true));
        assertFalse(key.fresh(false, false, () -> false));
        assertTrue(key.fresh(true, false, () -> false), "a quick tap");
        assertTrue(key.fresh(true, false, () -> false), "and another");
    }

    /** The server closes the menu while a letter typed into its search box is still down and repeating. */
    @Test
    void aLetterHeldInAScreenIsTyping() {
        assertFalse(key.fresh(false, true, () -> true));
        assertFalse(key.fresh(true, false, () -> true));
        assertFalse(key.fresh(true, false, () -> true));
        assertFalse(key.fresh(false, false, () -> false));
        assertTrue(key.fresh(true, false, () -> true));
        assertFalse(key.fresh(true, true, () -> true), "nothing counts while a screen is open");
    }
}
