package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class CalcFormatTest {
    @Test
    void chatLabelsAndEdits() {
        assertEquals("1,250,000", CalcFormat.number(1250000));
        assertEquals("-1,234.57", CalcFormat.number(-1234.567));
        assertEquals("1.5", CalcFormat.number(1.50));
        assertEquals("= 9,999", CalcFormat.chat("9999", 9999, "off", true).label());
        assertEquals("= −10,000 (−10k) · Enter fills it in", CalcFormat.chat("-10k", -10000, "result", true).label());
        assertEquals(Optional.of(" 2k / 2 = 1,000"), CalcFormat.chat(" 2k / 2", 1000, "equation", true).replacement());
        assertEquals(Optional.of("1250.67"), CalcFormat.chat("x", 1250.666, "result", false).replacement());
        assertTrue(CalcFormat.chat("1".repeat(256), 1, "equation", true).replacement().isEmpty());
    }

    @Test
    void signBoundsBeforeRounding() {
        assertEquals(Optional.of("1"), CalcFormat.sign(1.8, "down", true).replacement());
        assertEquals(Optional.of("2"), CalcFormat.sign(1.5, "nearest", true).replacement());
        assertEquals(Optional.of("2"), CalcFormat.sign(1.1, "up", true).replacement());
        assertEquals(Optional.of("999999999999999"), CalcFormat.sign(999999999999999L, "up", true).replacement());
        assertEquals("Cannot work it out: signs take 0 to 999 trillion", CalcFormat.sign(-.1, "up", true).label());
        assertTrue(CalcFormat.sign(1e15, "down", false).replacement().isEmpty());
    }

    /** 4.35 * 100 is 434.99999999999994 to the computer. The player typed 435. */
    @Test
    void signIsNotOneOffFromBinaryFractions() {
        assertEquals(Optional.of("435"), CalcFormat.sign(4.35 * 100, "down", true).replacement());
        assertEquals(Optional.of("9430"), CalcFormat.sign(8200 * 1.15, "down", true).replacement());
        assertEquals(Optional.of("110"), CalcFormat.sign(100 * 1.1, "up", true).replacement());
        assertEquals(Optional.of("434"), CalcFormat.sign(434.9999, "down", true).replacement());
        assertEquals(Optional.of("436"), CalcFormat.sign(435.0001, "up", true).replacement());
    }
}
