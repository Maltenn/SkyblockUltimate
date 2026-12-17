package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RomanTest {
    @Test
    void canonicalClassLevelsOnly() {
        Map.of("I", 1, "IV", 4, "IX", 9, "XIV", 14, "XL", 40, "XLIX", 49, "L", 50)
                .forEach((text, expected) -> assertEquals(expected, Roman.parse(text).orElseThrow(), text));
        for (String bad : List.of("", "IIII", "LI", "IL", "ABC")) assertTrue(Roman.parse(bad).isEmpty(), bad);
    }
}
