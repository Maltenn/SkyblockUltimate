package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.FarmEventPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class FarmEventPatternsTest {
    @Test void examplesAndBoundaries() {
        for (var key : List.of(START, END, DROP, MAIN, ALL, OUT, IN)) {
            for (String line : key.examples()) assertTrue(key.compiled().matcher(line).matches(), line);
        }
        for (String drop : DROP.examples()) {
            assertFalse(PestLootPatterns.RARE.compiled().matcher(drop).matches());
        }
        for (String pest : PestLootPatterns.RARE.examples()) assertFalse(DROP.compiled().matcher(pest).matches());
        assertFalse(OUT.compiled().matcher(IN.examples().getFirst()).matches());
        assertTrue(START.compiled().matcher(START.examples().getFirst().replace("60", "105")).matches());
    }
}
