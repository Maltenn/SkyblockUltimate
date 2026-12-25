package io.github.maltenn.skyblockultimate.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.world.WorldShapeRegistry;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Good, soon, bad and information stay apart for every kind of colour blindness. Each pair is simulated with the
 * full-strength matrices of Machado, Oliveira and Fernandes (2009) on linear light and measured with CIEDE2000;
 * 15 is a difference seen at a glance (1 is the smallest a trained eye sees). Contrast: {@link ThemeContrastTest}.
 */
class SafeColorsTest {
    private static final double APART = 15;
    private static final List<ColorRef> STATUS = List.of(ThemeTokens.SUCCESS, ThemeTokens.WARNING, ThemeTokens.DANGER,
            ThemeTokens.INFO);
    private static final Map<String, double[][]> EYES = eyes();

    private static Map<String, double[][]> eyes() {
        Map<String, double[][]> eyes = new LinkedHashMap<>();
        eyes.put("full colour", new double[][] {{1, 0, 0}, {0, 1, 0}, {0, 0, 1}});
        eyes.put("protanopia", new double[][] {{0.152286, 1.052583, -0.204868}, {0.114503, 0.786281, 0.099216},
                {-0.003882, -0.048116, 1.051998}});
        eyes.put("deuteranopia", new double[][] {{0.367322, 0.860646, -0.227968}, {0.280085, 0.672501, 0.047413},
                {-0.011820, 0.042940, 0.968881}});
        eyes.put("tritanopia", new double[][] {{1.255528, -0.076749, -0.178779}, {-0.078411, 0.930809, 0.147602},
                {0.004733, 0.691367, 0.303900}});
        return eyes;
    }

    /** The pairs closer than {@link #APART} for somebody. */
    private static List<String> alike(Theme theme) {
        List<String> alike = new ArrayList<>();
        EYES.forEach((eye, matrix) -> {
            for (int i = 0; i < STATUS.size(); i++) {
                for (int j = i + 1; j < STATUS.size(); j++) {
                    double apart = difference(lab(theme.color(STATUS.get(i)), matrix), lab(theme.color(STATUS.get(j)), matrix));
                    if (apart < APART) {
                        alike.add(String.format(Locale.ROOT, "%s, %s: %s and %s are %.1f apart", theme.id(), eye,
                                STATUS.get(i), STATUS.get(j), apart));
                    }
                }
            }
        });
        return alike;
    }

    @Test
    void theToneColoursStayApartForEveryone() {
        for (Theme theme : Themes.ALL) {
            assertEquals(List.of(), alike(SafeColors.apply(theme, true)));
            assertNotEquals(List.of(), alike(theme), "the normal colours pass too: is the option still needed?");
        }
    }

    /** Pairs of the reference data published with the CIEDE2000 paper (Sharma, Wu and Dalal, 2005). */
    @Test
    void theDifferenceMatchesItsReference() {
        assertEquals(2.0425, difference(new double[] {50, 2.6772, -79.7751}, new double[] {50, 0, -82.7485}), 1e-4);
        assertEquals(27.1492, difference(new double[] {50, 2.5, 0}, new double[] {73, 25, -18}), 1e-4);
        assertEquals(1.2644, difference(new double[] {60.2574, -34.0099, 36.2677}, new double[] {60.4626, -34.1751, 39.4387}), 1e-4);
    }

    @Test
    void offChangesNothing() {
        for (Theme theme : Themes.ALL) {
            assertSame(theme, SafeColors.apply(theme, false));
            assertEquals(0xFF50FA7B, theme.color(ColorRef.argb(0xFF50FA7B)));
        }
        Theme on = SafeColors.apply(Themes.MODERN, true);
        assertSame(on, SafeColors.apply(on, true));
        assertEquals(Themes.MODERN.color(ThemeTokens.ACCENT), on.color(ThemeTokens.ACCENT));
        assertEquals(Themes.MODERN.color(ThemeTokens.RARITY_LEGENDARY), on.color(ThemeTokens.RARITY_LEGENDARY));
        assertTrue(on.derive(Id.of("more"), Map.of(), Map.of()).safeColors(), "a theme made from it keeps the colours");
    }

    @Test
    void aFixedStatusShadeIsReplacedAndANameIsNot() {
        Theme on = SafeColors.apply(Themes.MODERN, true);
        assertEquals(SafeColors.SUCCESS, on.color(ColorRef.argb(0xFF50FA7B)));
        assertEquals(SafeColors.DANGER & 0xFFFFFF | 0x60000000, SafeColors.map(0x60F7768E), "keeps its alpha");
        assertEquals(SafeColors.WARNING, SafeColors.map(0xFFE0AF68));
        assertEquals(0xFF55FF55, SafeColors.map(0xFF55FF55), "in the world the game's green names a thing");
        assertEquals(SafeColors.SUCCESS, SafeColors.mapSlot(0xFF55FF55));
        assertEquals(SafeColors.DANGER, SafeColors.mapSlot(0xFFFF5555));
        assertEquals(0xFFFF55FF, SafeColors.mapSlot(0xFFFF55FF));
        for (int soon : new int[] {0xFF9E64, 0xFFAA00, 0xFFBA28, 0xFFFF55})
            assertEquals(SafeColors.WARNING, SafeColors.mapSlot(0xFF000000 | soon));
    }

    /** The lists are searched in order: an entry out of order would never be found. */
    @Test
    void everyListedShadeIsFound() {
        for (int rgb : new int[] {0x35C987, 0x9ECE6A, 0x50FF80}) assertEquals(SafeColors.SUCCESS, SafeColors.map(0xFF000000 | rgb));
        for (var field : SafeColors.class.getDeclaredFields()) {
            if (field.getType() != int[].class) continue;
            int[] list;
            try {
                field.setAccessible(true);
                list = (int[]) field.get(null);
            } catch (IllegalAccessException e) {
                throw new AssertionError(e);
            }
            for (int i = 1; i < list.length; i++) assertTrue(list[i - 1] < list[i], field.getName() + " at " + i);
        }
    }

    @Test
    void marksInTheWorldFollow() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        WorldShapeRegistry shapes = new WorldShapeRegistry(thread);
        var box = new Shape.Outline(new Box(new Vec3(0, 0, 0), new Vec3(1, 1, 1)), 0xFFFF4040, true, false);
        var label = new Shape.Label(new Vec3(0, 1, 0), "Mine", 0xFFFF55FF, false, false);
        shapes.add(List.of(box, label));
        assertSame(box, shapes.shapes().getFirst());
        shapes.setSafeColors(true);
        assertEquals(List.of(new Shape.Outline(box.box(), SafeColors.DANGER, true, false), label), shapes.shapes());
        shapes.setSafeColors(false);
        assertSame(box, shapes.shapes().getFirst());
    }

    private static double[] lab(int argb, double[][] eye) {
        double[] light = {linear(argb >> 16 & 255), linear(argb >> 8 & 255), linear(argb & 255)};
        double[] seen = new double[3];
        for (int i = 0; i < 3; i++) {
            seen[i] = Math.clamp(eye[i][0] * light[0] + eye[i][1] * light[1] + eye[i][2] * light[2], 0, 1);
        }
        double x = curve((.4124564 * seen[0] + .3575761 * seen[1] + .1804375 * seen[2]) / .95047);
        double y = curve(.2126729 * seen[0] + .7151522 * seen[1] + .0721750 * seen[2]);
        double z = curve((.0193339 * seen[0] + .1191920 * seen[1] + .9503041 * seen[2]) / 1.08883);
        return new double[] {116 * y - 16, 500 * (x - y), 200 * (y - z)};
    }

    private static double linear(int channel) {
        double c = channel / 255.0;
        return c <= .04045 ? c / 12.92 : Math.pow((c + .055) / 1.055, 2.4);
    }

    private static double curve(double t) {
        return t > 216.0 / 24389 ? Math.cbrt(t) : (24389.0 / 27 * t + 16) / 116;
    }

    /** CIEDE2000. */
    private static double difference(double[] a, double[] b) {
        double chroma = (Math.hypot(a[1], a[2]) + Math.hypot(b[1], b[2])) / 2;
        double g = .5 * (1 - Math.sqrt(Math.pow(chroma, 7) / (Math.pow(chroma, 7) + Math.pow(25, 7))));
        double a1 = a[1] * (1 + g), a2 = b[1] * (1 + g);
        double c1 = Math.hypot(a1, a[2]), c2 = Math.hypot(a2, b[2]);
        double h1 = hue(a[2], a1), h2 = hue(b[2], a2);
        boolean grey = c1 * c2 == 0;
        double turn = grey ? 0 : h2 - h1;
        if (turn > 180) turn -= 360;
        else if (turn < -180) turn += 360;
        double dl = b[0] - a[0], dc = c2 - c1, dh = 2 * Math.sqrt(c1 * c2) * Math.sin(Math.toRadians(turn / 2));
        double l = (a[0] + b[0]) / 2, c = (c1 + c2) / 2;
        double h = grey ? h1 + h2 : Math.abs(h1 - h2) <= 180 ? (h1 + h2) / 2 : ((h1 + h2 + 360) / 2) % 360;
        double t = 1 - .17 * Math.cos(Math.toRadians(h - 30)) + .24 * Math.cos(Math.toRadians(2 * h))
                + .32 * Math.cos(Math.toRadians(3 * h + 6)) - .2 * Math.cos(Math.toRadians(4 * h - 63));
        double sl = 1 + .015 * (l - 50) * (l - 50) / Math.sqrt(20 + (l - 50) * (l - 50));
        double sc = 1 + .045 * c, sh = 1 + .015 * c * t;
        double rt = -Math.sin(Math.toRadians(60 * Math.exp(-Math.pow((h - 275) / 25, 2)))) * 2
                * Math.sqrt(Math.pow(c, 7) / (Math.pow(c, 7) + Math.pow(25, 7)));
        return Math.sqrt(Math.pow(dl / sl, 2) + Math.pow(dc / sc, 2) + Math.pow(dh / sh, 2) + rt * dc / sc * dh / sh);
    }

    private static double hue(double b, double a) {
        double h = Math.toDegrees(Math.atan2(b, a));
        return h < 0 ? h + 360 : h;
    }
}
