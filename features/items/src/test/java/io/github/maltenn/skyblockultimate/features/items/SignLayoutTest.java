package io.github.maltenn.skyblockultimate.features.items;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SignLayoutTest {
    @Test
    void detectsFreeLinesAndCutsAtWords() {
        var one = SignLayout.read(List.of(" bow ", "^^^", "Enter query", ""));
        assertTrue(one.isSearch());
        assertEquals(1, one.queryLines());
        assertEquals("bow", one.query());
        assertEquals(new SignLayout.Split("Aspect of the", "", true), one.split("Aspect of the End", 15));
        assertEquals(new SignLayout.Split("abcd", "", true), one.split("abcdef", 4));
        var two = SignLayout.read(List.of(" Aspect of ", " the End ", "^ ^ ^", "Search"));
        assertTrue(two.isSearch());
        assertEquals(2, two.queryLines());
        assertEquals("Aspect of the End", two.query());
        assertEquals(new SignLayout.Split("Aspect of the", "End", false), two.split(two.query(), 15));
        assertEquals(new SignLayout.Split("Aspect", "of the", true), two.split(two.query(), 6));
        assertEquals(1, SignLayout.read(List.of("", "Search", "", "")).queryLines());
        assertFalse(SignLayout.read(List.of("", "^^^", "Enter amount", "")).isSearch());
        assertFalse(SignLayout.read(Collections.nCopies(4, "")).isSearch());
    }
}
