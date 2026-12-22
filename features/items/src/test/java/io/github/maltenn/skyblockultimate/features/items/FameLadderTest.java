package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.List;

class FameLadderTest {
    @Test
    void orderedAndAccentInsensitive() {
        var rank = FameLadder.find("new player");
        assertEquals(0, rank.fame());
        var rest = FameLadder.after(rank.name(), 24);
        assertEquals(23, rest.size());
        for (var next : rest) {
            assertTrue(next.fame() > rank.fame());
            rank = next;
        }
        assertEquals(FameLadder.find("ATTACHE"), FameLadder.find("Attaché"));
        assertEquals("Minister", FameLadder.next("Councilor").name());
        assertEquals(100000000, FameLadder.next("Councilor").fame());
        assertNull(FameLadder.next("Paragon"));
        assertNull(FameLadder.next("Unknown"));
        assertTrue(FameLadder.after("Unknown", 3).isEmpty());
    }

    @Test
    void museumAndRounding() {
        var rank = FameLadder.find("Councilor");
        assertEquals(1.2, FameLadder.museumFactor(2.592, rank));
        assertEquals(1, FameLadder.museumFactor(0.5, rank));
        assertEquals(1, FameLadder.museumFactor(5, rank));
        assertEquals(12672, FameLadder.perCookie(2.2 * 1.2));
        assertEquals(65901, FameLines.gems(13180001));
    }
}
