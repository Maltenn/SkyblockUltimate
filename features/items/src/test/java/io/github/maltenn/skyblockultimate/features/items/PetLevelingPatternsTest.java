package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PetLevelingPatternsTest {
    @Test
    void namesAndBounds() {
        var pattern = PetLevelingPatterns.UP.compiled();
        for (String name : new String[]{"Squid", "Rose Dragon", "Rabbit ✦", "Ender Dragon"}) {
            String level = name.equals("Squid") ? "19" : name.equals("Ender Dragon") ? "81" : "100";
            var match = pattern.matcher("Your " + name + " leveled up to level " + level + "!");
            assertTrue(match.matches());
            assertEquals(name.replace(" ✦", ""), match.group("pet"));
            assertEquals(level, match.group("level"));
        }
        assertFalse(pattern.matcher("Your Bee leveled up to level 0!").matches());
        assertFalse(pattern.matcher("Your Squid leveled up to level 1000!").matches());
        assertFalse(pattern.matcher("SKILL LEVEL UP Fishing 50").matches());
    }
}
