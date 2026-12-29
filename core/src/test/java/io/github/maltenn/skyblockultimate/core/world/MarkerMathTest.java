package io.github.maltenn.skyblockultimate.core.world;

import static io.github.maltenn.skyblockultimate.core.world.MarkerMath.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import org.junit.jupiter.api.Test;

class MarkerMathTest {
    private static final MarkerLook KEEP = MarkerLook.KEEP;
    private static final MarkerLook CUSTOM = new MarkerLook(100, 8, 20, 40, true, 12, 5,
            "filled", true, "off", 1.5, 32, 3, "always");

    @Test
    void defaultsMatchOriginalRenderer() {
        for (double d : new double[]{0, 1, 2, 4, 8, 30, 64, 500}) {
            assertEquals((float) Math.clamp(d / 8, .25, 4), labelScale(KEEP, d));
            assertTrue(shown(KEEP, d) && labelShown(KEEP, d) && beamShown(KEEP, d) && boxShown(KEEP));
            for (boolean original : new boolean[]{true, false}) {
                assertEquals(1f, alpha(KEEP, d, original));
                assertEquals(original, throughWalls(KEEP, original));
                assertEquals(original, filled(KEEP, original));
                assertEquals(original, distanceText(KEEP, original));
            }
        }
        assertEquals(320, beamTop(KEEP, 70));
        assertEquals(401, beamTop(KEEP, 400));
        for (int a = 0; a <= 255; a++) {
            for (float f : new float[]{.25f, .35f, .8f, 1f}) {
                assertEquals(Math.round(a * f) << 24 | 123, withAlpha(a << 24 | 123, f));
            }
        }
    }

    @Test
    void smoothFadesAndHardLimit() {
        assertEquals(NEAR_FLOOR, alpha(CUSTOM, 0, true));
        assertEquals(1f, alpha(CUSTOM, 0, false));
        assertEquals(1f, alpha(CUSTOM, 8, true));
        assertEquals(1f, alpha(CUSTOM, 20, false));
        for (int d = 21; d <= 40; d++) {
            assertTrue(alpha(CUSTOM, d, false) < alpha(CUSTOM, d - 1, false));
        }
        assertEquals(.84375f, alpha(CUSTOM, 25, false));
        assertEquals(0f, alpha(CUSTOM, 40, false));
        assertTrue(shown(CUSTOM, 40));
        assertFalse(shown(CUSTOM, 41));
        assertEquals(1f, alpha(CUSTOM, Double.NaN, true));
    }

    @Test
    void labelsSayHowFarInWords() {
        assertEquals("Forge · 10 m", labelText("Forge", true, 9.6));
        assertEquals("Forge", labelText("Forge", false, 9.6));
        assertEquals("10 m", labelText("", true, 9.6));
    }

    @Test
    void lettersAreWholePixels() {
        double focal = 540 / Math.tan(Math.toRadians(35)); // 1080 pixels high, 70 degrees
        for (double d : new double[]{.5, 8, 32}) assertEquals(2, labelPixels(KEEP, d, focal, 1080));
        assertEquals(3, labelPixels(KEEP, 20, focal * 4 / 3, 1440));
        assertEquals(4, labelPixels(KEEP, 20, focal * 2, 2160));
        assertEquals(2, labelPixels(KEEP, 20, 540 / Math.tan(Math.toRadians(55)), 1080), "a wide view shrinks no name");
        assertEquals(4, labelPixels(KEEP, 20, focal * 4, 1080), "nor does the zoom make it huge");
        assertEquals(1, labelPixels(KEEP, 200, focal, 1080));
        assertEquals(1, labelPixels(KEEP, 20, 200, 300));
        assertEquals(3, labelPixels(CUSTOM, 20, focal, 1080), "1.5 times the size");
    }

    @Test
    void farNamesAreSmaller() {
        double focal = 720 / Math.tan(Math.toRadians(55)); // Marc's 1440 pixels high with a wide view
        int before = 9;
        for (double d = 1; d < 400; d++) {
            int now = labelPixels(KEEP, d, focal, 1440);
            assertTrue(now <= before, "never grows with distance");
            before = now;
        }
        assertEquals(3, labelPixels(KEEP, 32, focal, 1440));
        assertEquals(2, labelPixels(KEEP, 50, focal, 1440));
        assertEquals(1, labelPixels(KEEP, 113, focal, 1440));
        assertEquals(2, labelPixels(KEEP, 200, focal * 1.5, 2160), "never below half");
    }

    @Test
    void textThroughWallsStaysBeforeTheFogInItsOrder() {
        double before = 0;
        for (double d = .1; d < 2000; d *= 1.3) {
            double now = d * beforeFog(d);
            assertTrue(now > before && now < 8 && now <= d);
            before = now;
        }
    }

    @Test
    void sizeAndVisibility() {
        assertEquals(6f, labelScale(CUSTOM, 100));
        assertFalse(labelShown(CUSTOM, 2));
        assertTrue(labelShown(CUSTOM, 3));
        assertFalse(beamShown(CUSTOM, 4));
        assertTrue(beamShown(CUSTOM, 5));
        assertEquals(82, beamTop(CUSTOM, 70));
        assertTrue(filled(CUSTOM, false));
        assertTrue(throughWalls(CUSTOM, false));
        assertFalse(distanceText(CUSTOM, true));
        for (int opacity : new int[]{0, 50}) {
            var look = new MarkerLook(opacity, 0, 50, 30, false, 0, 0, "off", false, "on", 1, 64, 0, "never");
            assertEquals(opacity / 100f, alpha(look, 30, false));
            assertFalse(boxShown(look) || beamShown(look, 10) || labelShown(look, 10) || throughWalls(look, true));
            assertTrue(distanceText(look, false));
        }
        assertThrows(IllegalArgumentException.class, () -> new MarkerLook(100, 0, 0, 0, true, 0, 0,
                "keep", true, "keep", Double.NaN, 64, 0, "keep"));
    }

    @Test
    void noLookShowsAMobThroughWalls() {
        var always = new MarkerLook(60, 1, 20, 40, false, 9, 3, "filled", true, "on", 1.5, 50, 2, "always", 80, true, 5);
        assertTrue(throughWalls(always, false));
        assertFalse(throughWalls(living(always), false));
        assertEquals(new MarkerLook(60, 1, 20, 40, false, 9, 3, "filled", true, "on", 1.5, 50, 2, "keep", 80, true, 5),
                living(always));
        assertSame(KEEP, living(KEEP));
    }

    @Test
    void labelsAndLinesHaveTheirOwnLook() {
        var look = new MarkerLook(20, 0, 20, 40, true, 0, 0, "keep", true, "keep", 1, 64, 0, "keep", 80, true, 5);
        assertEquals(.8f, labelAlpha(look, 5));
        assertEquals(.2f, alpha(look, 5, false));
        assertEquals(0f, labelAlpha(look, 40));
        assertEquals(1f, labelAlpha(KEEP, 500));
        assertEquals(5f, width(look, 2.5f));
        assertEquals(3f, width(look, 1.5f));
        assertEquals(2.5f, width(KEEP, 2.5f));
        for (double bad : new double[]{0.4, 9, Double.NaN}) {
            assertThrows(IllegalArgumentException.class, () -> new MarkerLook(100, 0, 0, 0, true, 0, 0,
                    "keep", true, "keep", 1, 64, 0, "keep", 100, false, bad));
        }
    }
}
