package io.github.maltenn.skyblockultimate.platform.render;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class HudFixHookTest {
    @Test
    void bothEdgesSnapAndBothSpritesShareTheNearestCenter() {
        for (int scale = 1; scale <= 6; scale++) {
            for (int pixels = 853; pixels <= 1931; pixels++) {
                int gui = Math.ceilDiv(pixels, scale);
                int cross = (gui - 15) / 2;
                int indicator = gui / 2 - 8;
                double aim = edge(pixels, scale, cross, 15);
                double bar = edge(pixels, scale, indicator, 16);
                assertEquals(pixels / 2.0, aim + 7.5 * scale, 0.501);
                assertEquals(pixels / 2.0, bar + 8 * scale, 0.501);
                assertEquals(aim + 7.5 * scale, bar + 8 * scale, 0.501);
                int top = gui / 2 + 9;
                double below = (top + HudFixHook.shift(pixels, scale, 15, top - 16)) * scale;
                assertEquals(aim + 16 * scale, below, 0.001);
            }
        }
    }

    private static double edge(int pixels, int scale, int origin, int size) {
        float offset = HudFixHook.shift(pixels, scale, size, origin);
        double left = (origin + offset) * scale;
        assertEquals(Math.rint(left), left, 0.001);
        double right = (origin + offset + size) * scale;
        assertEquals(Math.rint(right), right, 0.001);
        return left;
    }

    @Test
    void noZeroLabelOrLostHalfHeartEvenAboveARow() {
        assertEquals("", HudFixHook.extraHearts(0));
        assertEquals("+0.5", HudFixHook.extraHearts(1));
        assertEquals("+10", HudFixHook.extraHearts(20));
        assertEquals("+12.5", HudFixHook.extraHearts(25));
    }
}
