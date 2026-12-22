package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.api.skyblock.ComboBar.GeckoPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class GeckoPatternsTest {
    @Test
    void blockBoundariesAndNames() {
        assertFalse(HEADER.compiled().matcher("Guild > ACTIVE MODIFIERS!").matches());
        assertTrue(DIVIDER.compiled().matcher("▬".repeat(30)).matches());
        assertFalse(DIVIDER.compiled().matcher("▬".repeat(29)).matches());
        assertFalse(MODIFIER.compiled().matcher("Revivalist").matches());
        for (String name : MODIFIER.examples()) {
            var match = MODIFIER.compiled().matcher("  + " + name + "!");
            assertTrue(match.matches());
            assertEquals(name, match.group("name"));
        }
        assertFalse(MENU.compiled().matcher("Dungeon Modifiers").matches());
        assertFalse(DAMAGE.compiled().matcher("Big damage in: ").matches());
        assertFalse(MOB.compiled().matcher("Gecko").matches());
    }
}
