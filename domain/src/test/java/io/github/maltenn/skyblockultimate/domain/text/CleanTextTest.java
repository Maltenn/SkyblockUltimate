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

    /** Any mix of what Hypixel writes comes out as the character-by-character definition says. */
    @Test
    void cleansEveryMixTheSameWay() {
        String[] parts = {"a", "Purse: ", "\u00a7", "\u00a7a", "\u00a7\ud83d\udc7e", " ", "\u00a0", "\u2007", "\u202f", "\u200b", "\ue010",
                "\ud83c\udf82", "\ud83c", "\u007f", "\n", "❤", "❈", "\u0085", "é"};
        var random = new java.util.Random(7);
        for (int i = 0; i < 20_000; i++) {
            StringBuilder text = new StringBuilder();
            for (int n = random.nextInt(7); n > 0; n--) text.append(parts[random.nextInt(parts.length)]);
            assertEquals(defined(text.toString()), CleanText.clean(text.toString()));
        }
    }

    private static String defined(String text) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); ) {
            int c = text.codePointAt(i);
            i += Character.charCount(c);
            if (c == '\u00a7') {
                if (i < text.length()) i += Character.charCount(text.codePointAt(i));
                continue;
            }
            int type = Character.getType(c);
            if (Character.isSupplementaryCodePoint(c) || type == Character.FORMAT || type == Character.CONTROL
                    || type == Character.PRIVATE_USE) {
                continue;
            }
            out.appendCodePoint(c == '\u00a0' || c == '\u2007' || c == '\u202f' ? ' ' : c);
        }
        return out.toString().stripTrailing();
    }
}
