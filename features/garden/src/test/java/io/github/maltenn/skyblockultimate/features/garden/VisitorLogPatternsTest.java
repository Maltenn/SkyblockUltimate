package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.garden.VisitorLogPatterns.*;

class VisitorLogPatternsTest {
    @Test void examplesAndGroups() {
        for (var pattern : ALL) {
            for (String line : pattern.examples()) {
                var m = pattern.compiled().matcher(line);
                assertTrue(m.matches(), line);
                if (pattern == ACCEPTED) assertEquals(line, "OFFER ACCEPTED with " + m.group("name") + " (" + m.group("rarity") + ")");
                else if (pattern == BONUS) assertEquals(line, "+" + m.group("amount") + " " + m.group("kind"));
                else if (pattern == TITLE) assertEquals(line, (m.group("page") == null ? "" :
                        "(" + m.group("page") + "/" + m.group("pages") + ") ") + "Visitor's Logbook");
                else if (pattern != CHARMED) assertEquals(line.substring(line.lastIndexOf(' ') + 1), m.group("count"));
            }
        }
        var chat = ACCEPTED.compiled().matcher("   OFFER ACCEPTED with Madame Eleanor Q. Goldsworth III (NEW)");
        assertTrue(chat.matches());
        assertEquals("Madame Eleanor Q. Goldsworth III", chat.group("name"));
        assertEquals("NEW", chat.group("rarity"));
        assertTrue(BONUS.compiled().matcher("+1.2M Farming Experience ❤").matches());
        assertTrue(COUNT.compiled().matcher("Offers Accepted: 1,204").matches());
        assertTrue(VISITED.compiled().matcher("Times Visited: 1,204").matches());
        assertFalse(ACCEPTED.compiled().matcher("OFFER ACCEPTED").matches());
        assertFalse(TITLE.compiled().matcher("Visitor's Logbook extra").matches());
        assertFalse(BONUS.compiled().matcher("+5 Copper").matches());
    }
}
