package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class CompactNumberTest {
    @Test
    void roundsBeforeChoosingUnit() {
        assertEquals("0", CompactNumber.format(0, 3));
        assertEquals("999", CompactNumber.format(999, 3));
        assertEquals("1k", CompactNumber.format(1_000, 3));
        assertEquals("1.23k", CompactNumber.format(1_234, 3));
        assertEquals("12.3k", CompactNumber.format(12_345, 3));
        assertEquals("123k", CompactNumber.format(123_456, 3));
        assertEquals("1M", CompactNumber.format(999_950, 3));
        assertEquals("1.23M", CompactNumber.format(1_234_567, 3));
        assertEquals("1.2M", CompactNumber.format(1_200_000, 3));
        assertEquals("2B", CompactNumber.format(2_000_000_000, 3));
        assertEquals("1T", CompactNumber.format(1_000_000_000_000L, 3));
        assertEquals("1.2M", CompactNumber.format(1234567, 2));
        assertEquals("1.2346M", CompactNumber.format(1234567, 5));
        assertEquals("9220000T", CompactNumber.format(Long.MAX_VALUE, 3));
    }
}
