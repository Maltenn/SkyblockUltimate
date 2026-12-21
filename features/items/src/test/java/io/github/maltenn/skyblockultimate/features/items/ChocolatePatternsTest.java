package io.github.maltenn.skyblockultimate.features.items;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.ChocolatePatterns.*;

class ChocolatePatternsTest {
    @Test
    void examplesAndNearMisses() {
        for (var pattern : ALL) for (String line : pattern.examples())
            assertTrue(pattern.compiled().matcher(line).matches(), line);
        for (var p : List.of(COST, BALANCE)) {
            for (String line : List.of("20  Chocolate", "20 \uE001 Chocolate", "20 \uE001Chocolate"))
                assertTrue(p.compiled().matcher(line).matches());
            for (String line : List.of("31,737.78 Chocolate per second", "+854 Chocolate per second",
                    "All-time Chocolate: 379,343,228,937", "1,23 Chocolate"))
                assertFalse(p.compiled().matcher(line).matches());
        }
        assertFalse(TITLE.compiled().matcher("Chocolate Factory").matches());
        assertFalse(HOPPITY.compiled().matcher("Hoppity's Collection").matches());
        assertFalse(HOPPITY.compiled().matcher("Hoppity's Hunt").matches());
    }

    @Test
    void receipts() {
        for (String name : List.of("Supreme Chocolate Bar", "Rabbit's Foot", "Hot-Chocolate Mixin")) {
            for (String suffix : List.of("", " x5", " x2")) {
                var m = BOUGHT.compiled().matcher("You bought " + name + suffix + "!");
                assertTrue(m.matches());
                assertEquals(name, m.group("item"));
                assertEquals(suffix.isEmpty() ? null : suffix.substring(2), m.group("amount"));
            }
        }
        assertFalse(BOUGHT.compiled().matcher("You bought a bonus charge for the Experimentation Table! (1/3)").matches());
    }
}
