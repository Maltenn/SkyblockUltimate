package io.github.maltenn.skyblockultimate.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ColorsTest {
    @Test
    void darkTextOverTheWorldIsLiftedAndTheRestStays() {
        for (int fine : new int[] {0xFFFFFFFF, 0xFF5555FF, 0xFFFFAA00, 0xFF00AA00, 0x80FF5555}) {
            assertEquals(fine, Colors.readable(fine), Integer.toHexString(fine));
        }
        int blue = Colors.readable(0xCC0000AA);
        assertEquals(0xCC, blue >>> 24, "its alpha stays");
        assertTrue((blue & 0xFF) > (blue >> 16 & 0xFF) + 80, "still blue: " + Integer.toHexString(blue));
        assertTrue((blue >> 8 & 0xFF) > 70, Integer.toHexString(blue));
        assertEquals(0xFF606060, Colors.readable(0xFF000000), "black turns grey");
        assertEquals(blue, Colors.readable(blue), "lifted once");
    }

    @Test
    void theCoinIsDrawnInWholeDevicePixels() {
        assertEquals(1, PixelArt.coinPixel(9, 2), "a card's symbol");
        assertEquals(1.5f, PixelArt.coinPixel(16, 2), "a slot at GUI scale 2");
        assertEquals(1, PixelArt.coinPixel(9, 3));
        assertEquals(8 / 9f, PixelArt.coinPixel(8, 1), 1e-5f, "too small for whole pixels: it fits the square");
    }
}
