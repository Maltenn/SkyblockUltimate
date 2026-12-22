package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PunchPatternsTest {
    @Test
    void wholeLinesOnly() {
        for (var pattern : PunchPatterns.ALL) {
            for (var example : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(example).matches(), example);
                assertFalse(pattern.compiled().matcher("[MVP+] Someone: " + example).matches());
            }
        }
        var punch = PunchPatterns.PUNCH.compiled().matcher(PunchPatterns.PUNCH.examples().getFirst());
        assertTrue(punch.matches());
        assertEquals("ThorQOM", punch.group("name"));
        assertEquals("25", punch.group("amount"));
        var limit = PunchPatterns.LIMIT.compiled().matcher(PunchPatterns.LIMIT.examples().getFirst());
        assertTrue(limit.matches());
        assertEquals("20", limit.group("max"));
        for (String rank : new String[]{"VIP+", "YOUTUBE", "MVP++", "OTHER"}) {
            var match = PunchPatterns.PUNCH.compiled().matcher(
                    "PUNCHCARD! You punched [" + rank + "] A_2 and both regained +31s Rift Time!");
            assertTrue(match.matches());
            assertEquals("31", match.group("amount"));
            assertEquals("A_2", match.group("name"));
        }
    }
}
