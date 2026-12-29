package io.github.maltenn.skyblockultimate.core.ui;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class PaletteTest {
    private static int[] picture(int... colorAndCount) {
        int[] out = new int[256];
        int at = 0;
        for (int i = 0; i < colorAndCount.length; i += 2) {
            Arrays.fill(out, at, at += colorAndCount[i + 1], colorAndCount[i]);
        }
        return out;
    }

    @Test
    void theStrongColoursOfAPictureAndNoneOfItsOutline() {
        int[] found = Palette.of(picture(0xFF101010, 60, 0xFFD02020, 40, 0xFFE8C040, 20, 0xFF3050D0, 20));
        assertEquals(0xFFD02020, found[0], "the most common one first");
        assertEquals(Set.of(0xFFD02020, 0xFFE8C040, 0xFF3050D0), Arrays.stream(found).boxed().collect(Collectors.toSet()));
    }

    @Test
    void shadesOfOneColourAreOne() {
        assertEquals(1, Palette.of(picture(0xFF20A040, 40, 0xFF28A848, 40, 0xFF30B050, 40)).length);
    }

    @Test
    void aFewStrayPixelsAndAnEmptyPictureSayNothing() {
        assertEquals(1, Palette.of(picture(0xFF20A040, 150, 0xFFFF00FF, 2)).length);
        assertArrayEquals(Palette.NONE, Palette.of(new int[256]));
        assertArrayEquals(Palette.NONE, Palette.of(picture(0xFF000000, 256)));
        assertArrayEquals(Palette.NONE, Palette.of(picture(0x40FF0000, 256)));
        assertArrayEquals(Palette.NONE, Palette.of(new int[0]));
    }

    @Test
    void neverMoreThanAHandfulAndAllApart() {
        int[] rainbow = new int[4096];
        for (int i = 0; i < rainbow.length; i++) {
            rainbow[i] = 0xFF000000 | java.awt.Color.HSBtoRGB(i / 4096f, 1, 1);
        }
        int[] found = Palette.of(rainbow);
        assertEquals(Palette.MOST, found.length);
        for (int a : found) {
            for (int b : found) {
                assertTrue(a == b || Palette.distance(a, b) > 90);
            }
        }
    }

    @Test
    void leatherTakesItsDye() {
        assertArrayEquals(new int[] {0xFF800000, 0x00000000}, Palette.tinted(new int[] {0xFF80FFFF, 0}, 0xFF0000));
    }
}
