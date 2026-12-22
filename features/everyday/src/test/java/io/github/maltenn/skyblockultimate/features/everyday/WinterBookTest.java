package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class WinterBookTest {
    private final Instant now = Instant.parse("2026-12-21T00:00:00Z");

    @Test
    void crossingAndArrival() {
        var book = new WinterBook();
        book.tab(now.getEpochSecond(), 360L);
        assertFalse(book.crossing(now, 300));
        assertTrue(book.crossing(now.plusSeconds(60), 300));
        book.tab(now.getEpochSecond(), 420L);
        assertFalse(book.crossing(now.plusSeconds(70), 300));
        assertFalse(book.crossing(now.plusSeconds(121), 300));
        var arrival = new WinterBook();
        arrival.tab(now.getEpochSecond(), 240L);
        assertFalse(arrival.crossing(now, 300));
        assertFalse(arrival.crossing(now.plusSeconds(1), 300));
    }

    @Test
    void calendarFallbackExceptDecember() {
        var book = new WinterBook();
        for (int month : List.of(11, 12)) {
            var window = SkyblockEvent.JERRYS_WORKSHOP.current(Instant.parse("2026-" + month + "-01T00:00:00Z"));
            var time = window.end().minusSeconds(600);
            book.crossing(time, 300);
            if (month == 11) assertEquals(600L, book.left);
            else assertNull(book.left);
            book.tab(time.getEpochSecond(), 180L);
            book.crossing(time, 300);
            assertEquals(180L, book.left);
            book.tab(0, null);
        }
    }

    @Test
    void caughtOnceIncludingBoundary() {
        var book = new WinterBook();
        book.caught(100);
        assertTrue(book.summon("A", true, 5100).own());
        assertFalse(book.summon("B", false, 5100).own());
        book.caught(5200);
        assertFalse(book.summon("C", false, 10300).own());
        assertEquals(4, book.seen);
        book.expire(100300, 90);
        assertNull(book.spawn);
    }

    @Test
    void onlyParticipantsSeeDefense() {
        var book = new WinterBook();
        var idle = WinterBook.Defense.read(List.of("Wave 2", "Your Total Damage: 0"));
        assertFalse(book.sidebar(idle));
        assertEquals(Element.EMPTY, new WinterCard(null, null, idle).render());
        var active = WinterBook.Defense.read(List.of("Wave 3", "Your Total Damage: 1.2k (#12)",
                "Your Cube Damage: 0", "Magma Cubes Left: -4", "Next Wave: Soon!"));
        assertEquals(1200L, active.damage());
        assertEquals(-4L, active.magma());
        assertTrue(book.sidebar(active));
        assertFalse(new WinterBook().sidebar(active));
        var rows = new WinterCard(null, null, active).render().toString();
        assertTrue(rows.contains("Soon"));
        assertFalse(rows.contains("Cube damage"));
        assertFalse(rows.contains("Magma Cubes"));
    }
}
