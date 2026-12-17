package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.FightBook.Event.*;
import static io.github.maltenn.skyblockultimate.features.world.FightBook.Phase.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;
import org.junit.jupiter.api.Test;

class FightBookTest {
    private final CreatureCatalog catalog = new CreatureCatalog(Set.of());
    private final FightBook book = new FightBook(new FightBook.Options(32, true, 20, 10,
            Set.of("king_minos", "sphinx", "manticore"), 16));
    private final Vec3 player = new Vec3(0, 64, 0);
    private final FightBook.Seen king = seen(1, 3, "King Minos 42M/100M❤");

    private FightBook.Seen seen(int id, int x, String line) {
        var tag = MythTag.parse(line).orElseThrow();
        return new FightBook.Seen(id, player.add(x, 0, 0), tag, tag.name() == null ? null : catalog.resolve(tag.name()));
    }

    private List<FightBook.Event> read(long now, FightBook.Seen... tags) {
        return book.update(List.of(tags), player, now).stream().map(FightBook.Change::event).toList();
    }

    @Test
    void phaseTransitionsAcrossBothTagForms() {
        read(0, king);
        assertEquals(List.of(PHASE_STARTED), read(100, seen(1, 3, "75 Hits")));
        var f = book.get(1);
        assertEquals(42000000, f.lastHealth);
        assertEquals(HITS, f.phase);
        assertTrue(read(200, seen(1, 3, "40 Hits")).isEmpty());
        assertEquals(75, f.initialHits);
        assertEquals(40, f.hits);
        assertEquals(List.of(PHASE_ENDED), read(300, king));
        assertEquals(FIGHT, f.phase);
        var separate = seen(2, 4, "30 Hits");
        assertEquals(List.of(PHASE_STARTED), read(400, separate, king));
        assertTrue(read(500, king, separate).isEmpty());
        assertEquals(2, f.number);
        assertEquals(30, f.initialHits);
        assertEquals(List.of(PHASE_ENDED), read(600, king));
        assertNull(book.get(2));
    }

    @Test
    void unrelatedHitsAndNamedFirstRead() {
        read(0, king);
        assertTrue(read(1, seen(2, 13, "5 Hits"), seen(3, 3, "Jerry 3 Hits")).isEmpty());
        assertEquals(FIGHT, book.get(1).phase);
        book.reset();
        assertTrue(read(2, seen(1, 3, "5 Hits")).isEmpty());
        assertEquals(List.of(PHASE_STARTED), read(3, seen(1, 3, "King Minos 5 Hits")));
    }

    @Test
    void questionDeathTimeoutAndFocus() {
        var sphinx = seen(2, 2, "Sphinx");
        var common = seen(3, 1, "Gaia Construct 10/50❤");
        read(0, common, king, sphinx);
        assertEquals(QUESTION, book.focus(player).phase);
        assertEquals(List.of(ENDED), read(100, common, king, seen(2, 2, "Sphinx 0/50❤")));
        assertEquals(DEAD, book.get(2).phase);
        assertEquals(1, book.focus(player).id);
        read(200, common);
        assertEquals(3, book.focus(player).id);
        assertTrue(read(5099).isEmpty());
        assertEquals(List.of(ENDED), read(5100));
        assertEquals(List.of(ENDED), read(5200));
        assertTrue(book.fights().isEmpty());
    }

    @Test
    void thresholdCrossingsOnly() {
        var low = seen(1, 3, "King Minos 20M/100M❤");
        read(0, king);
        assertEquals(List.of(LOW), read(1, low));
        read(2, king);
        assertTrue(read(3, low).isEmpty());
        book.reset();
        assertTrue(read(4, low).isEmpty());
        assertTrue(read(5, seen(1, 3, "King Minos 5M/100M❤")).isEmpty());
        read(6, seen(2, 1, "Sphinx 15/30❤"));
        assertEquals(List.of(LOW), read(7, seen(2, 1, "Sphinx 10/30❤")));
    }

    @Test
    void delayedMissingMarkIsOnceAndCanClear() {
        var tags = new FightBook.Seen[]{king, seen(2, 1, "Minos Hunter 20/30❤"),
                seen(3, 17, "Sphinx 20/30❤"), seen(4, 1, "Manticore 20/30❤ ★")};
        read(0, tags);
        assertTrue(read(1999, tags).isEmpty());
        assertEquals(List.of(NO_SHURIKEN), read(2000, tags));
        assertTrue(book.get(1).missing);
        assertTrue(read(2400, tags).isEmpty());
        read(3000, seen(1, 3, "King Minos 42M/100M❤ ★"));
        assertFalse(book.get(1).missing);
        assertTrue(read(4000, tags).isEmpty());
        assertFalse(book.get(1).missing);
    }
}
