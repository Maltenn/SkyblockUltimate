package io.github.maltenn.skyblockultimate.platform.ui;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class DeathHudTest {
    @Test
    void hiddenFromTheScreenUntilThePlayerLives() {
        assertFalse(DeathHud.next(false, false, true), "no death screen, as with instant respawn: nothing flickers");
        assertTrue(DeathHud.next(false, true, true));
        assertTrue(DeathHud.next(true, false, true), "the screen is gone, the player not back yet");
        assertFalse(DeathHud.next(true, false, false));
    }
}
