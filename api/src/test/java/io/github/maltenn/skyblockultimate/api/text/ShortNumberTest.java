package io.github.maltenn.skyblockultimate.api.text;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ShortNumberTest {
    @Test
    void wholeNumbers() {
        assertEquals("0", ShortNumber.of(0L));
        assertEquals("999", ShortNumber.of(999L));
        assertEquals("1k", ShortNumber.of(1_000L));
        assertEquals("1.2k", ShortNumber.of(1_234L));
        assertEquals("1.3k", ShortNumber.of(1_250L));
        assertEquals("2.6M", ShortNumber.of(2_550_000L));
        assertEquals("52k", ShortNumber.of(52_000L));
        assertEquals("999.9k", ShortNumber.of(999_900L));
        assertEquals("1M", ShortNumber.of(999_960L));
        assertEquals("4.5B", ShortNumber.of(4_500_000_000L));
        assertEquals("1.2T", ShortNumber.of(1_200_000_000_000L));
        assertEquals("5000T", ShortNumber.of(5_000_000_000_000_000L));
        assertEquals("−6.1k", ShortNumber.of(-6_100L));
        assertEquals("−9223372T", ShortNumber.of(Long.MIN_VALUE));
    }

    @Test
    void fractions() {
        assertEquals("170.5", ShortNumber.of(170.5));
        assertEquals("170", ShortNumber.of(170.04));
        assertEquals("1k", ShortNumber.of(999.96));
        assertEquals("−0.5", ShortNumber.of(-0.5));
        assertEquals("0", ShortNumber.of(-0.04));
    }
}
