package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class GoldenFishPatternsTest {
    @Test
    void onlyGameAnnouncements() {
        for (var pattern : GoldenFishPatterns.ALL) {
            for (String example : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(example).matches(), example);
            }
            for (String other : List.of("TROPHY FISH! You caught a Golden Fish GOLD.",
                    "You spot a Golden Goblin!", "From beneath the lava appears a Magma Slug.",
                    "Name: The Golden Fish is weak!", "The golden fish is weak!",
                    "The Golden Fish swims back beneath the lava....")) {
                assertFalse(pattern.compiled().matcher(other).matches(), other);
            }
        }
    }
}
