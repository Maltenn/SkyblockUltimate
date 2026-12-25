package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.render.MoveBook.Change;
import io.github.maltenn.skyblockultimate.core.render.MoveBook.Point;
import java.util.List;
import org.junit.jupiter.api.Test;

class MoveBookTest {
    private final MoveBook<String> book = new MoveBook<>(String::equals);

    private Change<String> change(int slot, String kind, int delta, int remaining) {
        return new Change<>(slot, new Point(slot * 20, 5), kind, delta, remaining);
    }

    private void shift(int from, int to, long now) {
        book.transfer(List.of(change(from, "a", -8, 0), change(to, "a", 8, 8)), now, 120);
    }

    @Test
    void shiftAndRedirectFromVisiblePosition() {
        shift(0, 1, 0);
        Point halfway = book.at(1).position(60);
        assertEquals(new Point(15, 5), halfway);
        shift(1, 2, 60);
        assertNull(book.at(1));
        assertEquals(halfway, book.at(2).position(60));
        book.expire(179);
        assertEquals(1, book.size());
        book.expire(180);
        assertEquals(0, book.size());
    }

    @Test
    void shiftSplitsAndKeepsExistingMergeCountsStationary() {
        book.transfer(List.of(change(1, "a", -8, 2), change(2, "a", 3, 64),
                change(3, "a", 5, 5)), 0, 120);
        assertEquals(2, book.size());
        assertEquals(3, book.at(2).target().delta());
        assertEquals(5, book.at(3).target().delta());
        assertEquals(book.at(2).from(), book.at(3).from());
    }

    @Test
    void numberKeyExchangesBothPicturesAndCloseClears() {
        book.transfer(List.of(change(1, "a", -1, 0), change(2, "a", 1, 1),
                change(2, "b", -2, 0), change(1, "b", 2, 2)), 10, 120);
        assertEquals("b", book.at(1).target().kind());
        assertEquals("a", book.at(2).target().kind());
        book.clear();
        assertEquals(0, book.size());
    }

    @Test
    void ambiguousOrUnbalancedMovesStayVanilla() {
        book.transfer(List.of(change(1, "a", -2, 0), change(2, "a", -2, 0), change(3, "a", 4, 4),
                change(4, "b", -5, 0), change(5, "b", 3, 3)), 0, 120);
        assertEquals(0, book.size());
    }

    @Test
    void bounded() {
        for (int i = 0; i <= MoveBook.LIMIT; i++) shift(0, i + 1, 0);
        assertEquals(MoveBook.LIMIT, book.size());
    }

    @Test
    void newestWinsEvenWhenOlderChanges() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new SmoothSwapRegistry(thread);
        var older = registry.show(1);
        assertEquals(60, registry.duration());
        var newer = registry.show(999);
        older.set(200);
        assertEquals(720, registry.duration());
        newer.close();
        newer.set(300);
        assertEquals(200, registry.duration());
        older.close();
        assertEquals(0, registry.duration());
    }

    @Test
    void everyCurveStartsAndEndsAtItsSlots() {
        for (var curve : io.github.maltenn.skyblockultimate.api.render.SmoothSwaps.Curve.values()) {
            assertEquals(0, curve.at(0), 1e-6, curve.name());
            assertEquals(1, curve.at(1), 1e-6, curve.name());
            assertEquals(1, curve.at(5), 1e-6, curve.name());
            for (float t = 0; t <= 1; t += .05f) assertTrue(curve.at(t) >= 0 && curve.at(t) < 1.06, curve + " " + t);
        }
    }
}
