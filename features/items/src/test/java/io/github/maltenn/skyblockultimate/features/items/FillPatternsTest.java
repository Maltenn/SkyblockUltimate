package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class FillPatternsTest {
    @Test void examplesAndNonLevels() {
        var top = FillPatterns.TOP;
        var expected = List.of(List.of("1,023.4", "2,140", "8"), List.of("7.2", "96", "1"),
                List.of("1,023.4", "2,140", "8"), List.of("5.1", "64", "1"));
        for (int i = 0; i < top.examples().size(); i++) {
            var m = top.compiled().matcher(top.examples().get(i));
            assertTrue(m.matches());
            assertEquals(expected.get(i), List.of(m.group("price"), m.group("amount"), m.group("orders")));
        }
        for (String line : List.of("Price per unit: 5.3 coins", "Order amount: 64x",
                "Filled: 24/64 (37.5%)", "5 coins each"))
            assertFalse(top.compiled().matcher(line).matches());
    }
}
