package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.ReorderPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SignSuggestions.Suggestion;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReorderPatternsTest {
    @Test
    void examples() {
        for (var pattern : ALL) {
            for (String example : pattern.examples()) {
                var match = pattern.compiled().matcher(example);
                assertTrue(match.matches(), example);
                if (pattern == SIDE) assertEquals(example.substring(3), match.group("side"));
                if (pattern == ITEMS || pattern == MISSING)
                    assertEquals(example.substring(example.lastIndexOf(' ', example.indexOf('x')) + 1,
                            example.indexOf('x')), match.group("amount"));
            }
        }
        assertFalse(OPTIONS.compiled().matcher("Order Options extra").matches());
        assertFalse(MISSING.compiled().matcher("missing items").matches());
        assertFalse(AMOUNT.compiled().matcher("Enter amount of crafts").matches());
    }

    @Test
    void decimalPrice() {
        assertEquals("5.1", new Suggestion("5.1", "Old price").text());
        for (String invalid : List.of("5.", ".5", "5.12", "1,000"))
            assertThrows(IllegalArgumentException.class, () -> new Suggestion(invalid, "Old price"));
    }
}
