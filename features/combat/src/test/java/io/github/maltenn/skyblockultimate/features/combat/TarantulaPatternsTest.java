package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class TarantulaPatternsTest {
    @Test
    void wholeLinesOnly() {
        for (var pattern : TarantulaPatterns.ALL) {
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
            for (String bad : List.of("Shoot me now!", "SHOOT ME! 5s", "5s", "5s 1/", "7s 8 hits",
                    TarantulaPatterns.HATCHLINGS.examples().getFirst() + " now")) {
                assertFalse(pattern.compiled().matcher(bad).matches());
            }
        }
        var timer = TarantulaPatterns.TIMER.compiled().matcher("12s 3/4");
        assertTrue(timer.matches());
        assertEquals("12", timer.group("seconds"));
        assertEquals("3", timer.group("count"));
        assertEquals("4", timer.group("of"));
    }
}
