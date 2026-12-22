package io.github.maltenn.skyblockultimate.core.render;

import static io.github.maltenn.skyblockultimate.core.render.NightVisionRule.scale;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.NightVision;
import org.junit.jupiter.api.Test;

class NightVisionRuleTest {
    @Test
    void smoothUsesFractionalTicksAndClampsAtBothEnds() {
        var rule = new NightVision(60, "smooth", 3);
        assertEquals(.6f, scale(rule, .4f, true, -1));
        assertEquals(.6f, scale(rule, .4f, false, 200));
        assertEquals(.6f, scale(rule, .4f, false, 60));
        assertEquals(.3f, scale(rule, .9f, false, 30));
        assertEquals(.005f, scale(rule, 1, false, .5f), .000001f);
        assertEquals(0f, scale(rule, 1, false, 0));
        assertEquals(0f, scale(rule, 1, false, -1));
        assertEquals(0f, scale(rule, 1, false, Float.NaN));
        assertEquals(.5f, scale(new NightVision(100, "smooth", 10), 1, false, 100));
    }

    @Test
    void holdAndZeroLengthFadeLastUntilExpiry() {
        for (var rule : new NightVision[]{new NightVision(60, "hold", 3), new NightVision(60, "smooth", 0)}) {
            assertEquals(.6f, scale(rule, .4f, false, .01f));
            assertEquals(0f, scale(rule, 1, false, 0));
        }
        assertEquals(0f, scale(new NightVision(0, "hold", 0), 1, true, -1));
    }

    @Test
    void vanillaScalesOnlyTheFlickerAndBoundsBadInputs() {
        var rule = new NightVision(30, "vanilla", 0);
        assertEquals(.45f, scale(NightVision.NONE, .45f, true, 300));
        assertEquals(.3f, scale(rule, .5f, false, 200));
        assertEquals(.15f, scale(rule, .5f, false, 199));
        assertEquals(.3f, scale(rule, 2, false, 10));
        assertEquals(0f, scale(rule, -1, false, 10));
        assertEquals(0f, scale(rule, Float.NaN, false, 10));
        assertEquals(0f, scale(new NightVision(0, "vanilla", 0), .9f, false, 10));
    }

    @Test
    void rejectsInvalidRules() {
        assertThrows(IllegalArgumentException.class, () -> new NightVision(-1, "hold", 1));
        assertThrows(IllegalArgumentException.class, () -> new NightVision(101, "hold", 1));
        assertThrows(IllegalArgumentException.class, () -> new NightVision(10, null, 1));
        assertThrows(IllegalArgumentException.class, () -> new NightVision(10, "blink", 1));
        assertThrows(IllegalArgumentException.class, () -> new NightVision(10, "smooth", -1));
        assertThrows(IllegalArgumentException.class, () -> new NightVision(10, "smooth", 11));
    }
}
