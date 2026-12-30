package io.github.maltenn.skyblockultimate.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class FragmentsTest {
    @Test
    void piecesCarryThePicturesOwnPixels() {
        int[] picture = new int[256];
        for (int i = 0; i < 256; i++) {
            picture[i] = i % 16 < 8 ? 0 : 0xFF000000 | i;
        }
        int[][] pieces = Fragments.of(picture, 16);
        assertEquals(Fragments.MOST, pieces.length);
        for (int[] piece : pieces) {
            assertEquals(Fragments.SIDE * Fragments.SIDE, piece.length);
            assertTrue(Arrays.stream(piece).filter(p -> p != 0).count() >= 8, "at least half of it is there");
            assertTrue(Arrays.stream(piece).allMatch(p -> p == 0 || (p & 0xFF) % 16 >= 8));
        }
        assertTrue(pieces[0][0] != pieces[Fragments.MOST - 1][0], "from all over the picture");
    }

    @Test
    void finePicturesAnimationsAndHeadsWork() {
        int[] fine = new int[64 * 64];
        Arrays.fill(fine, 0xFF336699);
        assertEquals(Fragments.MOST, Fragments.of(fine, 64).length);
        int[] frames = new int[16 * 48];
        Arrays.fill(frames, 256, frames.length, 0xFFFFFFFF);
        assertEquals(0, Fragments.of(frames, 16).length, "only the first picture of an animation");
        int[] face = new int[64];
        Arrays.fill(face, 0xFFCC9966);
        assertEquals(9, Fragments.of(face, 8).length);
    }

    @Test
    void nothingComesOfNothing() {
        assertEquals(0, Fragments.of(new int[0], 0).length);
        assertEquals(0, Fragments.of(new int[256], 16).length);
        assertEquals(0, Fragments.of(new int[4], 2).length);
        assertEquals(4, Fragments.stone(0xFF808080, 0xFFFFFF, 0).length);
    }
}
