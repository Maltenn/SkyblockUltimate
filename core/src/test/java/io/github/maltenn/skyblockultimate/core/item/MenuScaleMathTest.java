package io.github.maltenn.skyblockultimate.core.item;

import static io.github.maltenn.skyblockultimate.core.item.MenuScaleMath.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MenuScaleMathTest {
    @Test
    void allSlotCentresAndLastPixelSurvive() {
        for (double f : new double[]{0.5, 0.75, 1, 1.25, 1.5, 2}) {
            assertEquals(951.31, toGui(toFrame(951.31, f), f), 1e-9);
            assertTrue(virtual(953, f) * f >= 953);
            for (int slot = 0; slot < 54; slot++) {
                double x = Math.floor(toGui(102 + slot % 9 * 18 + 8, f));
                double y = Math.floor(toGui(67 + slot / 9 * 18 + 8, f));
                assertEquals(slot, (int) (toFrame(x, f) - 102) / 18 + 9 * ((int) (toFrame(y, f) - 67) / 18));
            }
        }
        assertEquals(234, anchor(anchor(234, 0.75, 1.5), 1.5, 0.75));
    }

    @Test
    void panelAndTooltipLimits() {
        assertEquals(262.0 / 222, fit(2, 480, 270, 176, 222, 4));
        assertEquals(0.75, fit(0.75, 480, 270, 176, 222, 4));
        assertEquals(1.5, tooltipFit(1.5, 400, 308, 4, false, 0.6));
        assertEquals(0.75, tooltipFit(1.5, 400, 308, 4, true, 0.6));
        assertEquals(0.6, tooltipFit(1.5, 900, 308, 4, true, 0.6));
        assertEquals(0.5, tooltipFit(0.5, 900, 308, 4, true, 0.6));
    }

    @Test
    void settingsAndPixelSteps() {
        assertThrows(IllegalArgumentException.class, () -> round(Double.NaN));
        assertEquals(0.5, round(-1));
        assertEquals(2, round(3));
        assertEquals(1.25, round(1.24));
        for (int scale : new int[]{2, 3}) {
            assertEquals((scale - 1.0) / scale, snap(0.95, scale, true));
            assertEquals((scale + 1.0) / scale, snap(1.05, scale, true));
            assertEquals(1, snap(1, scale, true));
            assertEquals(1.05, snap(1.05, scale, false));
        }
    }
}
