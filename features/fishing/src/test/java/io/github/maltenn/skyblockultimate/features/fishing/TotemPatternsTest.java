package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class TotemPatternsTest {
    @Test
    void examplesAndBoundaries() {
        for (var pattern : TotemPatterns.ALL) {
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
        }
        assertTrue(TotemPatterns.OWNER.compiled().matcher("Owner: abcdefghijklmnop").matches());
        assertFalse(TotemPatterns.OWNER.compiled().matcher("Owner: abcdefghijklmnopq").matches());
        for (String other : new String[]{"Radiant 29s", "[Lv5] Zombie", "Alex: use a Totem of Corruption", ""}) {
            assertFalse(TotemPatterns.NAME.compiled().matcher(other).matches());
            assertFalse(TotemPatterns.REMAINING.compiled().matcher(other).matches());
        }
    }

    @Test
    void units() {
        assertEquals(125, parse(" 2m 05s "));
        assertEquals(23, parse("23s"));
        assertEquals(180, parse("3m"));
    }

    private long parse(String text) {
        var timer = TotemPatterns.REMAINING.compiled().matcher(text);
        assertTrue(timer.matches());
        return TotemScan.seconds(timer).orElseThrow();
    }
}
