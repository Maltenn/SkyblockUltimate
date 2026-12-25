package io.github.maltenn.skyblockultimate.platform.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.BitSet;
import org.junit.jupiter.api.Test;

class FontCoverageTest {
    private static BitSet read(String cut) {
        return FontCoverage.read("/assets/skyblockultimate/font/oxanium/oxanium-" + cut + ".ttf");
    }

    @Test
    void readsWhatOxaniumHasAndLeavesTheRestToTheGame() {
        BitSet medium = read("medium");
        assertEquals(200, medium.cardinality());
        for (char c = ' '; c <= '~'; c++) {
            assertTrue(medium.get(c), "has " + c);
        }
        for (int c : new int[] {'❤', '✯', '☘', 0xE000, 0x1F600}) {
            assertFalse(medium.get(c), "lacks " + Integer.toHexString(c));
        }
        assertEquals(medium, read("semibold"), "one coverage serves both weights");
    }

    @Test
    void ourOwnFontAddsTheSignsWeWrite() {
        BitSet symbols = FontCoverage.read("/assets/skyblockultimate/font/sbu/symbols.ttf");
        for (int c : "✓✔✗✘✖←↑→↓↖↗↘↙★▶◀▲▼●○◆⚠≈".codePoints().toArray()) {
            assertTrue(symbols.get(c), "draws " + Character.toString(c));
        }
        assertFalse(symbols.intersects(read("medium")), "never a second drawing of a character Oxanium has");
        assertFalse(symbols.get('❤') || symbols.get('✯') || symbols.get('■'), "Hypixel's own signs stay the game's");
        BitSet both = UiFonts.coverage();
        assertTrue(both.get('a') && both.get('✓'));
    }

    @Test
    void anUnreadableFontCountsAsAscii() {
        BitSet ascii = read("missing");
        assertTrue(ascii.get('a') && ascii.get(' ') && ascii.get('~'));
        assertEquals(95, ascii.cardinality());
    }
}
