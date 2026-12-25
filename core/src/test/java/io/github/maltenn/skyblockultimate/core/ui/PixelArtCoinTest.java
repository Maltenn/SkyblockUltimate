package io.github.maltenn.skyblockultimate.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PixelArtCoinTest {
    @Test
    void theCoinIsDrawnInWholeDevicePixels() {
        assertEquals(1, PixelArt.coinPixel(9, 2), "a card's symbol");
        assertEquals(1.5f, PixelArt.coinPixel(16, 2), "a slot at GUI scale 2");
        assertEquals(1, PixelArt.coinPixel(9, 3));
        assertEquals(8 / 9f, PixelArt.coinPixel(8, 1), 1e-5f, "too small for whole pixels: it fits the square");
    }
}
