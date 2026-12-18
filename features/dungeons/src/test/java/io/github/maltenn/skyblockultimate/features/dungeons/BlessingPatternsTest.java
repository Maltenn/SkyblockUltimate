package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class BlessingPatternsTest {
    @Test
    void examplesAndKeys() {
        var keys = new HashSet<>();
        var groups = new ArrayList<String>();
        for (var pattern : BlessingPatterns.ALL) {
            assertTrue(keys.add(pattern.key()));
            for (String line : pattern.examples()) {
                var m = pattern.compiled().matcher(line);
                assertTrue(m.matches());
                if (m.groupCount() > 0) {
                    groups.add(m.group("type") + " " + m.group("level") + " "
                            + (m.namedGroups().containsKey("player") ? m.group("player") : "-"));
                }
                for (var key : List.of(DungeonCallouts.KEY_OBTAINED, DungeonCallouts.KEY_PICKED)) {
                    assertFalse(key.compiled().matcher(line).matches());
                    for (String example : key.examples()) assertFalse(pattern.compiled().matcher(example).matches());
                }
            }
            for (String miss : List.of("Player1 has obtained Wither Key!", "A Wither Key was picked up!",
                    "Your Blessing enchant got you double drops!", "Party > Player1: Blessing of Power V",
                    "DUNGEON BUFF!", "Blessing of Power Vextra", "DUNGEON BUFF! A Blessing of Life V!")) {
                assertFalse(pattern.compiled().matcher(miss).matches(), miss);
            }
        }
        assertEquals(List.of("Power V -", "Time V -", "Power V Player1", "Life II You", "Stone I null",
                "Power V -", "Wisdom II Player1", "Wisdom I -"), groups);
    }

    @Test
    void tailsAndRank() {
        var found = BlessingPatterns.FOUND;
        for (String line : found.examples()) assertTrue(found.compiled().matcher(line + " extra").matches());
        var match = found.compiled().matcher("DUNGEON BUFF! [VIP] Player1 found a Blessing of Time V!extra");
        assertTrue(match.matches());
        assertEquals("Player1", match.group("player"));
        var wizard = BlessingPatterns.GRANTED;
        assertTrue(wizard.compiled().matcher(wizard.examples().getFirst() + ".").matches());
    }
}
