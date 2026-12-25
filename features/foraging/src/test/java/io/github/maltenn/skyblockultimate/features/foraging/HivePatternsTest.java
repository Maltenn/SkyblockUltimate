package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class HivePatternsTest {
    @Test void examplesAndCaptures() {
        for (var p : HivePatterns.ALL) {
            for (String example : p.examples()) assertTrue(p.compiled().matcher(example).matches());
        }
        var buff = HivePatterns.BUFF.compiled().matcher("New buff: Honeyhives refill 20% faster.");
        assertTrue(buff.matches());
        assertEquals("Honeyhives refill 20% faster", buff.group("perk"));
        var refill = HivePatterns.REFILL.compiled().matcher(buff.group("perk"));
        assertTrue(refill.matches());
        assertEquals("20", refill.group("percent"));
        assertTrue(buff.reset(HivePatterns.BUFF.examples().get(1)).matches());
        assertFalse(refill.reset(buff.group("perk")).matches());
        assertTrue(buff.reset("New buff: Trees lathered with Honeycomb attract ✦ Critters 20% faster.").matches());
    }

    @Test void refillText() {
        var text = HivePatterns.REFILLING.compiled().matcher("Refill in: 1h 2m 3s");
        assertTrue(text.matches());
        assertEquals("123", text.group("hours") + text.group("minutes") + text.group("seconds"));
        for (String other : new String[]{"Refill in: ", "Refill in: soon", "Refill in: 5"}) {
            assertFalse(text.reset(other).matches(), other);
        }
    }

    @Test void otherMessages() {
        String start = "You stick your hand into the honeyhive and feel around";
        for (String line : new String[]{start, start + "...!", start + "abc", "QUEEN BEE!",
                "New buff: Gain +5% ∮ Sweep.", "New buff: Gain +50 ☘ Fig Fortune."}) {
            for (var p : HivePatterns.ALL) assertFalse(p.compiled().matcher(line).matches());
        }
    }
}
