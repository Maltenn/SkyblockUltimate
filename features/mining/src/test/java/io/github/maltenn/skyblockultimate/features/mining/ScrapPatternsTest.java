package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ScrapPatternsTest {
    @Test
    void wholeLinesIncludingPadding() {
        for (var pattern : ScrapPatterns.ALL) {
            for (String example : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(example).matches());
                assertTrue(pattern.compiled().matcher("  " + example + " ").matches());
            }
            for (String other : List.of("EXCAVATOR! You found a Suspicious Scrap",
                    "You received a ☘ Mining Fortune buff from your Mineshaft Mayhem perk!",
                    "MAYHEM! You received a ☘ Mining Fortune buff from your Mineshaft Mayhem perk!",
                    "[NPC] Gwendolyn: EXCAVATOR! You found a Suspicious Scrap!",
                    "MINESHAFT! A mineshaft portal spawned nearby!", "2x Suspicious Scrap")) {
                assertFalse(pattern.compiled().matcher(other).matches());
            }
        }
    }
}
