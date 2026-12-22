package io.github.maltenn.skyblockultimate.platform.render;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.BitSet;
import org.junit.jupiter.api.Test;

class ModelTextureTest {
    /** 64 by 64, see-through but for the one pixel at 10, 20. */
    private static ModelTexture oneDot() {
        BitSet drawn = new BitSet();
        drawn.set(20 * 64 + 10);
        return new ModelTexture(64, 64, drawn, new BitSet());
    }

    private static boolean clear(ModelTexture parts, float left, float top, float right, float bottom) {
        return parts.clear(left / 64, top / 64, right / 64, bottom / 64);
    }

    @Test
    void findsThePixelInsideOnly() {
        ModelTexture parts = oneDot();
        assertFalse(clear(parts, 8, 16, 16, 24));
        assertFalse(clear(parts, 10, 20, 11, 21));
        assertTrue(clear(parts, 11, 16, 16, 24));
        assertTrue(clear(parts, 0, 16, 10, 24));
        assertTrue(clear(parts, 8, 21, 16, 24));
    }

    @Test
    void countsPixelsThatAreOnlyPartlyCovered() {
        assertFalse(clear(oneDot(), 10.5f, 20.5f, 12, 22));
    }

    @Test
    void leavesPartsOutsideTheTextureAlone() {
        ModelTexture parts = oneDot();
        assertFalse(clear(parts, -1, 0, 4, 4));
        assertFalse(clear(parts, 60, 0, 65, 4));
        assertFalse(parts.clear(Float.NaN, 0, 1, 1));
    }

    @Test
    void findsHoles() {
        BitSet holes = new BitSet();
        holes.set(20 * 64 + 10);
        ModelTexture parts = new ModelTexture(64, 64, new BitSet(), holes);
        assertFalse(parts.solid(8 / 64f, 16 / 64f, 16 / 64f, 24 / 64f));
        assertTrue(parts.solid(11 / 64f, 16 / 64f, 16 / 64f, 24 / 64f));
    }
}
