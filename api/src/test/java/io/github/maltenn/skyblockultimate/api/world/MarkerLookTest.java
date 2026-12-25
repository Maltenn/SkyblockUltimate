package io.github.maltenn.skyblockultimate.api.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.DoubleFunction;
import org.junit.jupiter.api.Test;

class MarkerLookTest {
    private static MarkerLook ints(int opacity, int fadeNear, int fadeFar, int max, int height, int hide, int labelFar, int labelHide, int labelOpacity) {
        return new MarkerLook(opacity, fadeNear, fadeFar, max, true, height, hide, "keep", true, "keep", 1, labelFar, labelHide,
                "keep", labelOpacity, false, MarkerLook.LINE_WIDTH);
    }

    private static MarkerLook words(String box, String distance, String walls, double labelSize, double lineWidth) {
        return new MarkerLook(100, 0, 0, 0, true, 0, 0, box, true, distance, labelSize, 64, 0, walls, 100, false, lineWidth);
    }

    private static void limits(String name, double low, double high, double step, DoubleFunction<MarkerLook> look) {
        look.apply(low);
        look.apply(high);
        for (double bad : new double[]{low - step, high + step}) {
            assertEquals(name, assertThrows(IllegalArgumentException.class, () -> look.apply(bad)).getMessage());
        }
    }

    @Test void everyNumberHasBothLimits() {
        limits("opacity", 0, 100, 1, v -> ints((int) v, 0, 0, 0, 0, 0, 64, 0, 100));
        limits("fadeNear", 0, 32, 1, v -> ints(100, (int) v, 0, 0, 0, 0, 64, 0, 100));
        limits("fadeFar", 0, 1024, 1, v -> ints(100, 0, (int) v, 0, 0, 0, 64, 0, 100));
        limits("maxDistance", 0, 1024, 1, v -> ints(100, 0, 0, (int) v, 0, 0, 64, 0, 100));
        limits("beamHeight", 0, 320, 1, v -> ints(100, 0, 0, 0, (int) v, 0, 64, 0, 100));
        limits("beamHideNear", 0, 32, 1, v -> ints(100, 0, 0, 0, 0, (int) v, 64, 0, 100));
        limits("labelFar", 8, 256, 1, v -> ints(100, 0, 0, 0, 0, 0, (int) v, 0, 100));
        limits("labelHideNear", 0, 16, 1, v -> ints(100, 0, 0, 0, 0, 0, 64, (int) v, 100));
        limits("labelOpacity", 0, 100, 1, v -> ints(100, 0, 0, 0, 0, 0, 64, 0, (int) v));
        limits("labelSize", 0.5, 2, 0.01, v -> words("keep", "keep", "keep", v, 1));
        limits("lineWidth", 0.5, 8, 0.01, v -> words("keep", "keep", "keep", 1, v));
        assertThrows(IllegalArgumentException.class, () -> words("keep", "keep", "keep", Double.NaN, 1));
        assertThrows(IllegalArgumentException.class, () -> words("keep", "keep", "keep", 1, Double.NaN));
    }

    @Test void onlyKnownWords() {
        for (String box : new String[]{"outline", "filled", "off"}) assertEquals(box, words(box, "on", "never", 1, 1).box());
        assertThrows(IllegalArgumentException.class, () -> words("Outline", "keep", "keep", 1, 1));
        assertThrows(IllegalArgumentException.class, () -> words("keep", "always", "keep", 1, 1));
        assertThrows(IllegalArgumentException.class, () -> words("keep", "keep", null, 1, 1));
        assertTrue(MarkerLook.category(MarkerLook.RACE));
        assertFalse(MarkerLook.category("races") || MarkerLook.category(null));
    }
}
