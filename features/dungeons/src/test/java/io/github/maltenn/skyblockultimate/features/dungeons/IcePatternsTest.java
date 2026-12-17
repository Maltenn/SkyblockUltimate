package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class IcePatternsTest {
    @Test
    void onlyIceFill() {
        for (var pattern : IcePatterns.ALL) {
            for (var example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
            for (var other : List.of("Higher Or Lower", "Quiz", "Water Board", "Ice Path")) {
                assertFalse(pattern.compiled().matcher(other).matches());
            }
        }
    }
}
