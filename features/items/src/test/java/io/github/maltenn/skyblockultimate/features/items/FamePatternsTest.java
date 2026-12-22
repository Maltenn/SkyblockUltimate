package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.List;

class FamePatternsTest {
    @Test
    void fullLinesOnly() {
        for (var p : FamePatterns.ALL) {
            for (var sample : p.examples()) assertTrue(p.compiled().matcher(sample).matches(), sample);
            for (var bad : List.of("Your rank: ", "Next rank:", "Your total: Fame", "Bits Multiplier: x",
                    "Per Cookie: bits available", "Party > Alice: FAME RANK UP Senator",
                    "Bits Purse: 16,278", "Bits Available: 0/995,328")) {
                assertFalse(p.compiled().matcher(bad.strip()).matches(), bad);
            }
        }
        assertTrue(FamePatterns.BAR.compiled().matcher("                     86,820,000/100M".strip()).matches());
        var name = FamePatterns.RANK.compiled().matcher("Your rank: Attaché");
        assertTrue(name.matches());
        assertEquals("Attaché", name.group("rank"));
    }
}
