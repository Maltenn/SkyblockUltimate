package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

class LoadoutPatternsTest {
    @Test
    void anchoredExamples() {
        for (var pattern : LoadoutPatterns.ALL) {
            assertTrue(pattern.anchor().isPresent());
            for (var example : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(example).matches(), example);
            }
        }
    }

    @Test
    void fullNames() {
        var selector = LoadoutPatterns.SELECTOR.compiled();
        var match = selector.matcher("Slot 14: Locked");
        assertTrue(match.matches());
        assertEquals("14", match.group("number"));
        assertEquals("Locked", match.group("state"));
        assertFalse(selector.matcher("Slot 1").matches());
        assertFalse(selector.matcher("Loadout 1").matches());
        assertTrue(LoadoutPatterns.LOCKED.compiled().matcher("Loadout 12 Locked").matches());
        assertFalse(LoadoutPatterns.ICON.compiled().matcher("Loadout 12 Locked").matches());
    }
}
