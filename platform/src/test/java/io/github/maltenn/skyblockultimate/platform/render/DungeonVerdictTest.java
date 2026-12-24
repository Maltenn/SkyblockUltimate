package io.github.maltenn.skyblockultimate.platform.render;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DungeonVerdictTest {
    @Test
    void aNewEntityIsLookedAtAgainBecauseItsNameAndHeadMayComeLater() {
        assertFalse(RenderLimitHook.settled(false, 0));
        assertFalse(RenderLimitHook.settled(false, 9));
        assertTrue(RenderLimitHook.settled(false, 10));
    }

    @Test
    void whatIsHiddenStaysHidden() {
        assertTrue(RenderLimitHook.settled(true, 0));
    }
}
