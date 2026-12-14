package io.github.maltenn.skyblockultimate.domain.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class CleanTextTest {
    @Test
    void removesColourCodesEmojiFillersAndInvisibleCharacters() {
        assertEquals("Purse: 1,234", CleanText.clean("§6Purse: §61,234🎂"));
        assertEquals(" ⏣ Village", CleanText.clean(" §7⏣ §bVillage​  "));
        assertEquals("Bits: 5", CleanText.clean("Bits: 5"));
        assertEquals("", CleanText.clean("👾"));
    }

    @Test
    void keepsTheSymbolsThatCarryMeaning() {
        assertEquals("♲ Ironman ☀ ☽ ф Ⓑ", CleanText.clean("♲ Ironman ☀ ☽ ф Ⓑ"));
    }

    @Test
    void readsNumbersWithSeparatorsOnly() {
        assertEquals(1234567L, CleanText.number("1,234,567"));
        assertNull(CleanText.number("1.2B"));
        assertNull(CleanText.number(""));
        assertNull(CleanText.number(null));
        assertNull(CleanText.number("9999999999999999999999"));
    }
}
