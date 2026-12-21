package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class ChronomatronPatternsTest {
    @Test void examplesAreExclusive() {
        for (var pattern : ChronomatronPatterns.ALL) {
            for (var other : ChronomatronPatterns.ALL) {
                for (var example : other.examples()) {
                    assertEquals(pattern == other, pattern.compiled().matcher(example).matches());
                }
            }
            for (var bad : List.of("Timer:", "Round: x", "Remaining Clicks: 22")) {
                assertFalse(pattern.compiled().matcher(bad).matches());
            }
        }
        for (var other : List.of("Superpairs ➜ Stakes", "Ultrasequencer ➜ Stakes")) {
            assertFalse(ChronomatronPatterns.STAKES.compiled().matcher(other).matches());
        }
    }
}
