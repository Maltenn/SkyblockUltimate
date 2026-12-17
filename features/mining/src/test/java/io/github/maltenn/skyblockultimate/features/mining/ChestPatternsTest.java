package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ChestPatternsTest {
    @Test
    void examplesAndUnrelatedChat() {
        for (var pattern : ChestPatterns.ALL) {
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
            for (String line : new String[]{"You found Mithril with your Metal Detector!", "LAPIS CORPSE LOOT!",
                    "New day! Your Sky Mall buff changed!", "", "---------", "Player: You found a treasure chest!"}) {
                assertFalse(pattern.compiled().matcher(line).matches(), line);
            }
        }
        assertTrue(ChestPatterns.OPENED.compiled().matcher("   TREASURE CHEST LOCKPICKED!  ").matches());
        assertTrue(ChestPatterns.FOUND.compiled().matcher("YOU FOUND A POWDER CHEST").matches());
    }

    @Test
    void capturesBothOrders() {
        for (String line : new String[]{"+1,234 Gemstone Powder", "Gemstone Powder x1,234", "• 1,234 Gemstone Powder"}) {
            var match = ChestPatterns.REWARD.compiled().matcher(line);
            assertTrue(match.matches());
            assertEquals("1,234", match.group("amount"));
            assertEquals("Gemstone Powder", match.group("item"));
        }
    }
}
