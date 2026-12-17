package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class SilverfishPatternsTest {
    @Test
    void onlyIcePath() {
        var pattern = SilverfishPatterns.PUZZLE;
        for (String name : pattern.examples()) assertTrue(pattern.compiled().matcher(name).matches());
        for (String other : List.of("Ice Fill", "Boulder", "Creeper Beams", "Quiz"))
            assertFalse(pattern.compiled().matcher(other).matches());
    }
}
