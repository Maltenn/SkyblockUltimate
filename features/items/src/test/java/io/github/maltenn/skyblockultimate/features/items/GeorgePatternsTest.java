package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class GeorgePatternsTest {
    @Test
    void examplesAndAmbiguity() {
        for (var pattern : GeorgePatterns.ALL) {
            for (String line : pattern.examples()) assertTrue(pattern.compiled().matcher(line).matches());
        }
        for (String line : List.of("Click to view", "Coins: 0 bits", "2k coins or 10 coins",
                "2k or 3k coins", "2,00 coins", "-5 coins")) {
            assertFalse(GeorgePatterns.OFFER.compiled().matcher(line).matches(), line);
        }
    }
}
