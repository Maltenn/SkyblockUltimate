package io.github.maltenn.skyblockultimate.features.items;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SearchShorthandTest {
    @Test
    void wholeWordsOnly() {
        for (int i = 1; i <= 10; i++) {
            String suffix = "✪".repeat(Math.min(5, i)) + (i <= 5 ? "" : "➊➋➌➍➎".charAt(i - 6));
            assertEquals("Bow " + suffix, SearchShorthand.expand("Bow " + i + "*"));
        }
        assertEquals("[Lvl 1] Cat", SearchShorthand.expand("l1 Cat"));
        assertEquals("[Lvl 200] Dragon", SearchShorthand.expand("LVL200 Dragon"));
        assertEquals("\"NuLL Blade\"", SearchShorthand.expand("NuLL Blade"));
        for (String s : List.of("l100x", "Bow 5*x", "Bow5*", "l0 Cat", "lvl201 Cat", "Bow 11*", "Nullify")) {
            assertEquals(s, SearchShorthand.expand(s));
        }
    }
}
