package io.github.maltenn.skyblockultimate.features.world.relic;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.relic.RelicCatalog.Relic;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RelicBookTest {
    private final RelicBook book = new RelicBook(RelicCatalog.BUNDLED);

    private static Relic relic(int index) { return RelicCatalog.BUNDLED.get(index - 1); }
    private static Optional<Vec3> beside(int index, double blocks) {
        return Optional.of(relic(index).center().add(0, 0, blocks));
    }
    private RelicBook again() { return RelicBook.restore(RelicCatalog.BUNDLED, book.places(), book.count()); }

    @Test
    void ticksTheClosestWithinReach() {
        assertFalse(book.started());
        assertTrue(book.find(beside(9, -9), 1, 28).isEmpty());
        assertEquals(1, book.unknown());
        assertEquals(9, book.find(beside(9, -8), 2, 28).orElseThrow().index());
        assertTrue(book.tick(beside(9, 0)).isEmpty());
        assertEquals(1, book.known().size());
        assertTrue(book.tick(Optional.empty()).isEmpty());
        assertEquals(2, book.found());
        assertEquals(26, book.left());
    }

    @Test
    void neverTheNeighbour() {
        // 18 and 27 lie above each other.
        book.tick(beside(18, 0));
        assertTrue(book.tick(Optional.of(relic(18).center().add(0, 5, 0))).isEmpty());
        assertFalse(book.ticked(relic(27)));
    }

    @Test
    void countsAndEnd() {
        book.find(beside(1, 0), 27, 28);
        assertEquals(26, book.unknown());
        book.find(Optional.empty(), 40, 28);
        assertEquals(27, book.found());
        assertFalse(book.done());
        book.find(Optional.empty(), 28, 28);
        assertTrue(book.done());
        assertTrue(book.missing(relic(1).center(), 5).isEmpty());
        book.none();
        assertEquals(0, book.found());
        assertTrue(book.started());
        book.all();
        assertTrue(book.done());
        assertEquals(0, book.unknown());
    }

    @Test
    void nearestFirst() {
        var next = book.missing(relic(5).center(), 3);
        assertEquals(3, next.size());
        assertEquals(5, next.getFirst().index());
        book.tick(beside(5, 0));
        assertEquals(next.get(1), book.missing(relic(5).center(), 3).getFirst());
    }

    @Test
    void savesAndDamagedSaves() {
        assertFalse(again().started());
        book.find(beside(3, 0), 12, 28);
        book.tick(beside(20, 0));
        var back = again();
        assertEquals("3,20", back.places());
        assertEquals("12/28", back.count());
        assertTrue(back.started());
        for (String[] bad : List.of(new String[] {"3,20", "x"}, new String[] {"3,x", "12/28"}, new String[] {"0", "1/28"},
                new String[] {"29", "1/28"}, new String[] {"3", "29/28"}, new String[] {"3", "5"}, new String[] {"3", "1/2/3"})) {
            var empty = RelicBook.restore(RelicCatalog.BUNDLED, bad[0], bad[1]);
            assertEquals(0, empty.found(), String.join(" ", bad));
            assertFalse(empty.started());
        }
    }
}
