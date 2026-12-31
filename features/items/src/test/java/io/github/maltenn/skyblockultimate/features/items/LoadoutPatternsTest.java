package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import io.github.maltenn.skyblockultimate.api.skyblock.LoadoutChatPatterns;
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
    void confirmationsAreDisjoint() {
        var loadout = LoadoutChatPatterns.EQUIPPED;
        var renamed = LoadoutChatPatterns.RENAMED;
        var equipment = EquipmentPatterns.EQUIPPED;
        for (var pattern : java.util.List.of(loadout, renamed, equipment)) {
            for (var example : pattern.examples()) {
                assertEquals(pattern == equipment, equipment.compiled().matcher(example).matches(), example);
                assertEquals(pattern == loadout, loadout.compiled().matcher(example).matches(), example);
                assertEquals(pattern == renamed, renamed.compiled().matcher(example).matches(), example);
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
