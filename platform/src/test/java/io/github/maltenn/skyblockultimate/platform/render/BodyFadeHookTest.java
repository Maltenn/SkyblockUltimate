package io.github.maltenn.skyblockultimate.platform.render;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BodyFadeHookTest {
    @Test
    void keepsTheColourAndTakesAwayAlpha() {
        assertEquals(0x80123456, BodyFadeHook.faded(0xFF123456, .5f));
        assertEquals(0x40123456, BodyFadeHook.faded(0x80123456, .5f));
    }

    @Test
    void untintedFacesGetAFirstTint() {
        assertArrayEquals(new int[] {0x80FFFFFF, 0x80AA0000}, BodyFadeHook.tints(new int[] {0xFFAA0000}, .5f));
        int[] same = {1};
        assertEquals(same, BodyFadeHook.tints(same));
    }

    @Test
    void onlyBetweenBeginAndEnd() {
        assertFalse(BodyFadeHook.fading());
        BodyFadeHook.begin(.3f);
        assertTrue(BodyFadeHook.fading());
        BodyFadeHook.end();
        assertFalse(BodyFadeHook.fading());
        assertEquals(0xFF123456, BodyFadeHook.color(0xFF123456));
    }
}
