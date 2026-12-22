package io.github.maltenn.skyblockultimate.platform.render;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.BitSet;
import org.junit.jupiter.api.Test;

class ClearPartsTest {
    /** 64 by 64, see-through but for the one pixel at 10, 20. */
    private static ClearParts oneDot() {
        BitSet drawn = new BitSet();
        drawn.set(20 * 64 + 10);
        return new ClearParts(64, 64, drawn);
    }

    private static boolean clear(ClearParts parts, float left, float top, float right, float bottom) {
        return parts.clear(left / 64, top / 64, right / 64, bottom / 64);
    }

    @Test
    void findsThePixelInsideOnly() {
        ClearParts parts = oneDot();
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
        ClearParts parts = oneDot();
        assertFalse(clear(parts, -1, 0, 4, 4));
        assertFalse(clear(parts, 60, 0, 65, 4));
        assertFalse(parts.clear(Float.NaN, 0, 1, 1));
    }
}
