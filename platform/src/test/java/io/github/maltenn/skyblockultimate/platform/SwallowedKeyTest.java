package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SwallowedKeyTest {
    private static final int RELEASE = 0, PRESS = 1, REPEAT = -1, G = 10, W = 26;
    private final SwallowedKey swallowed = new SwallowedKey();

    @Test
    void holdingTheLastKeyOfACombinationNeverReachesTheGame() {
        assertFalse(swallowed.repeat(PRESS, G));
        swallowed.swallow(G);
        assertTrue(swallowed.repeat(REPEAT, G));
        assertTrue(swallowed.repeat(REPEAT, G));
        assertFalse(swallowed.repeat(REPEAT, W), "another key is not held back");
        assertFalse(swallowed.repeat(RELEASE, G), "the game still sees the release");
        assertFalse(swallowed.repeat(REPEAT, G));
    }

    @Test
    void aNewPressEndsItWhenTheReleaseWasLost() {
        swallowed.swallow(G);
        assertFalse(swallowed.repeat(PRESS, G));
        assertFalse(swallowed.repeat(REPEAT, G));
    }
}
