package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class EndFightPatternsTest {
    @Test
    void examplesIncludingRecordsAndRanks() {
        for (var pattern : EndFightPatterns.ALL) {
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
        }
        for (String example : EndFightPatterns.YOUR_DAMAGE.examples()) {
            assertFalse(EndFightPatterns.DAMAGE.compiled().matcher(example.trim()).matches());
        }
        var ranked = EndFightPatterns.DAMAGER.compiled().matcher("2nd Damager - [MVP+] FlamingZoom - 1,459,691");
        assertTrue(ranked.matches());
        assertEquals("FlamingZoom", ranked.group("player"));
        assertEquals("2", ranked.group("position"));
    }
}
