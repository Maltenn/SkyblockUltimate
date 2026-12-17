package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class MotesPatternsTest {
    @Test
    void examplesAndLookalikes() {
        for (var pattern : MotesPatterns.ALL) {
            assertTrue(pattern.examples().size() >= 2);
            for (String line : pattern.examples()) assertTrue(pattern.compiled().matcher(line).matches(), line);
        }
        for (String line : List.of("Cost: 50 Motes", "+10s Rift Time", "Sell price: 230 Coins",
                "Slayer Quest Cost: 2,000 Motes"))
            assertFalse(MotesPatterns.SELL.compiled().matcher(line).matches(), line);
        assertFalse(MotesPatterns.ORB.compiled().matcher("+10 Motes!").matches());
        assertFalse(MotesPatterns.ORB.compiled().matcher("You killed a Shy for 25 Motes!").matches());
    }
}
