package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class VolcanoPatternsTest {
    @Test
    void wholeHeader() {
        var header = VolcanoPatterns.HEADER;
        header.examples().forEach(s -> assertTrue(header.compiled().matcher(s).matches()));
        var words = header.compiled().matcher("Volcano: Very Quiet");
        assertTrue(words.matches() && words.group("status").equals("Very Quiet"));
        for (String line : new String[]{"Volcano:", "Volcano:   ", "Volcano", "Player Volcano: ACTIVE"}) {
            assertFalse(header.compiled().matcher(line).matches());
        }
    }

    @Test
    void eruptionWord() {
        var active = VolcanoPatterns.ERUPTING;
        active.examples().forEach(s -> assertTrue(active.compiled().matcher(s).matches()));
        assertTrue(active.compiled().matcher("Now erupting!").matches());
        assertFalse(active.compiled().matcher("INACTIVE").matches());
        assertFalse(active.compiled().matcher("preeruption").matches());
    }
}
