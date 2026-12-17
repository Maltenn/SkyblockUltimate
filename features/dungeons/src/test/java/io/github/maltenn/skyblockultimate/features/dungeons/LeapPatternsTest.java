package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.LeapPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class LeapPatternsTest {
    @Test
    void examplesAndBoundaries() {
        for (var pattern : List.of(TITLE, UNAVAILABLE, TEAMMATE, LEAPED)) {
            assertTrue(pattern.examples().size() >= 2);
            for (String line : pattern.examples()) assertTrue(pattern.compiled().matcher(line).matches(), line);
        }
        assertTrue(TITLE.compiled().matcher("Spirit Leap").matches());
        assertTrue(TITLE.compiled().matcher("Teleport to Player").matches());
        assertFalse(TITLE.compiled().matcher("Spirit Leap Shop").matches());
        for (String line : List.of("Click to teleport!", "", "Undead")) {
            assertFalse(UNAVAILABLE.compiled().matcher(line).matches());
        }
        var match = LEAPED.compiled().matcher("You have teleported to Player2!");
        assertTrue(match.matches());
        assertEquals("Player2", match.group("player"));
        assertFalse(LEAPED.compiled().matcher("Party > You have teleported to Player2!").matches());
    }

    @Test
    void members() {
        check("[312] [MVP+] Player1 ♲ (Mage L)", "Player1", "Mage", "L");
        check("[VIP] Player2 (Tank XL)", "Player2", "Tank", "XL");
        check("Player3 (EMPTY)", "Player3", "EMPTY", null);
        check("Player3 (DEAD)", "Player3", "DEAD", null);
        check("[88] Player4 (Archer)", "Player4", "Archer", null);
        assertFalse(TEAMMATE.compiled().matcher("Party (3)").matches());
        assertFalse(TEAMMATE.compiled().matcher("Secrets Found: 12").matches());
    }

    private void check(String line, String name, String role, String level) {
        var match = TEAMMATE.compiled().matcher(line);
        assertTrue(match.matches());
        assertEquals(name, match.group("name"));
        assertEquals(role, match.group("role"));
        assertEquals(level, match.group("level"));
    }
}
