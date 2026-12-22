package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.RareKind.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ShareBookTest {
    private final ShareBook book = new ShareBook();
    private final Vec3 dig = new Vec3(0, 70, 0);

    private Mob mob(int id, String name, int x) {
        return new Mob(id, name, OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(), false,
                Optional.empty(), false, List.of(), dig.add(x, 0, 0), Optional.empty());
    }

    @Test
    void editsReclassifyTheSameNearbyName() {
        var nearby = List.of(mob(1000, "Special", 2));
        book.configure(15, Set.of(), true);
        book.seen(dig, nearby, 0);
        assertNull(book.target(0));
        book.configure(15, Set.of("special"), true);
        book.seen(dig, nearby, 100);
        assertEquals(OTHER_RARE, book.target(100).kind());
        book.configure(15, Set.of(), true);
        book.seen(dig, nearby, 200);
        assertNull(book.target(200));
    }

    @Test
    void followsIdAndRequiresThreeNearbyMisses() {
        book.dug(INQUISITOR, dig, 0);
        book.seen(dig, List.of(mob(1, "Sphinx", 1), mob(2, "Minos Inquisitor", 13)), 100);
        assertEquals(new ShareBook.Target(INQUISITOR, dig, true, true, "own@0"), book.target(100));
        book.seen(dig, List.of(mob(2, "Minos Inquisitor", 8), mob(3, "Exalted Minos Inquisitor", 3)), 5000);
        assertEquals(new ShareBook.Target(INQUISITOR, dig.add(3, 0, 0), false, true, "own@0"), book.target(5000));
        book.seen(dig, List.of(mob(3, "Minos Inquisitor", 15)), 6000);
        assertEquals(15, book.target(6000).point().x());
        for (int i = 0; i < 3; i++) book.seen(dig.add(40, 0, 0), List.of(), 7000 + i);
        book.seen(dig, List.of(), 8000);
        book.seen(dig, List.of(), 9000);
        assertNotNull(book.target(9000));
        book.seen(dig, List.of(), 10000);
        assertNull(book.target(10000));
    }

    @Test
    void fallbackAndBorrowedTargets() {
        book.configure(15, Set.of("special"), true);
        book.dug(KING, dig, 0);
        book.seen(dig, List.of(mob(1, "King Minos", 2)), 5001);
        assertTrue(book.target(14999).approximate());
        assertNull(book.target(15000));
        book.seen(dig, List.of(mob(2, "Manticore", 33), mob(3, "Special", 3)), 16000);
        assertEquals(new ShareBook.Target(OTHER_RARE, dig.add(3, 0, 0), false, false, "other3"), book.target(16000));
    }

    @Test
    void independentSenders() {
        book.received("Bob", "party", SPHINX, dig, 0);
        assertEquals("replaced", book.received("bob", "party", KING, dig, 1).getFirst().reason());
        book.received("Alice", "guild", KING, dig.add(10, 0, 0), 2);
        assertEquals(1, book.entries().size());
        assertEquals("bob + Alice", book.entries().getFirst().names());
        assertTrue(book.dead("Bob", SPHINX).isEmpty());
        assertEquals("dead", book.dead("Bob", KING).getFirst().reason());
        assertEquals("Alice", book.entries().getFirst().names());
        assertEquals("died", book.died("ALICE").getFirst().reason());
        assertTrue(book.entries().isEmpty());
        book.received("Alice", "party", KING, dig, 10);
        assertTrue(book.expire(60009).isEmpty());
        assertEquals("expired", book.expire(60010).getFirst().reason());
    }

    @Test
    void arrivalNeedsContinuousAbsence() {
        book.received("Alice", "party", SPHINX, dig, 0);
        assertTrue(book.checkArrival(dig, List.of(), 0).isEmpty());
        assertTrue(book.checkArrival(dig, List.of(mob(1, "Sphinx", 30)), 5000).isEmpty());
        assertTrue(book.checkArrival(dig, List.of(), 6000).isEmpty());
        assertTrue(book.checkArrival(dig, List.of(), 10999).isEmpty());
        assertEquals("not_found", book.checkArrival(dig.add(0, 40, 0), List.of(), 11000).getFirst().reason());
    }

    @Test
    void repeatWindowAndReset() {
        book.filled("text", 100);
        assertTrue(book.repeat("text", 60099));
        assertFalse(book.repeat("other", 60099));
        assertFalse(book.repeat("text", 60100));
        book.received("Alice", "party", MANTICORE, dig, 0);
        assertEquals("left_island", book.reset().getFirst().reason());
        assertFalse(book.repeat("text", 200));
    }
}
