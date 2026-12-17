package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.CrimsonBoss.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.combat.MinibossClock.Edge;
import io.github.maltenn.skyblockultimate.features.combat.MinibossClock.Source;
import io.github.maltenn.skyblockultimate.features.combat.MinibossClock.State;
import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MinibossClockTest {
    private final Instant now = Instant.EPOCH;
    private final RespawnBook book = new RespawnBook(120);
    private final MinibossClock clock = new MinibossClock(book);

    @Test
    void killAndReminder() {
        assertEquals(Edge.SPAWNED, clock.sighted(BLADESOUL, now.minusSeconds(7)).edge());
        assertNull(clock.sighted(BLADESOUL, now.minusSeconds(2)));
        var kill = clock.kill(BLADESOUL, Source.KILL_LINE, now);
        assertEquals(7, kill.seconds());
        assertEquals(Edge.KILLED, kill.edge());
        assertNull(clock.kill(BLADESOUL, Source.DEATH_SEEN, now.plusSeconds(10)));
        var r = clock.reading(BLADESOUL, now);
        assertEquals(now.plusSeconds(120), r.earliest());
        assertEquals(r.earliest(), r.latest());
        assertTrue(clock.tick(now.plusSeconds(104), 15).isEmpty());
        var soon = clock.tick(now.plusSeconds(105), 15).getFirst();
        assertEquals(Edge.SOON, soon.edge());
        assertEquals(15, soon.seconds());
        assertTrue(clock.tick(now.plusSeconds(110), 15).isEmpty());
        clock.tick(now.plusSeconds(120), 15);
        assertEquals(State.DUE, clock.reading(BLADESOUL, now.plusSeconds(500)).state());
    }

    @Test
    void lateWarningsTeachAndKeepFirstAliveTime() {
        Instant t = now;
        for (int length : new int[]{110, 125, 150}) {
            clock.kill(ASHFANG, Source.DEATH_SEEN, t);
            t = t.plusSeconds(length);
            clock.tick(t, 15);
            assertEquals(Edge.SPAWNING, clock.warning(ASHFANG, t).edge());
            assertNull(clock.sighted(ASHFANG, t.plusSeconds(2)));
            t = t.plusSeconds(8);
        }
        assertEquals(8, clock.kill(ASHFANG, Source.KILL_LINE, t).seconds());
        assertEquals(t.plusSeconds(105), clock.reading(ASHFANG, t).earliest());
        assertEquals(t.plusSeconds(155), clock.reading(ASHFANG, t).latest());
    }

    @Test
    void emptyIsOnlyAnEstimate() {
        assertFalse(clock.absent(ASHFANG, true, now));
        assertFalse(clock.absent(ASHFANG, true, now.plusSeconds(1)));
        assertFalse(clock.absent(ASHFANG, true, now.plusSeconds(2)));
        Instant t = now.plusSeconds(3);
        assertTrue(clock.absent(ASHFANG, true, t));
        assertEquals(t, clock.reading(ASHFANG, t).earliest());
        assertEquals(t.plusSeconds(120), clock.reading(ASHFANG, t).latest());
        assertTrue(clock.tick(t, 15).isEmpty());
        clock.warning(ASHFANG, t.plusSeconds(50));
        assertEquals("", book.encode(ASHFANG));
        clock.kill(ASHFANG, Source.KILL_LINE, t.plusSeconds(60));
        for (int i = 61; i <= 70; i++) assertFalse(clock.absent(ASHFANG, true, t.plusSeconds(i)));
        assertEquals(Source.KILL_LINE, clock.reading(ASHFANG, t.plusSeconds(70)).source());
    }

    @Test
    void magmaSplits() {
        clock.sighted(MAGMA_BOSS, now);
        for (int i = 1; i < 20; i++) assertFalse(clock.absent(MAGMA_BOSS, true, now.plusSeconds(i)));
        assertEquals(State.ALIVE, clock.reading(MAGMA_BOSS, now.plusSeconds(19)).state());
        assertTrue(clock.absent(MAGMA_BOSS, true, now.plusSeconds(20)));
    }

    @Test
    void travelAndExpiry() {
        clock.configure(1, Set.of(BLADESOUL, ASHFANG), now);
        clock.server("a", now);
        clock.kill(BLADESOUL, Source.KILL_LINE, now);
        clock.server("b", now);
        assertNull(clock.next(now));
        clock.server("a", now.plusSeconds(30));
        assertEquals(now.plusSeconds(120), clock.reading(BLADESOUL, now.plusSeconds(30)).latest());
        clock.server("b", now.plusSeconds(30));
        clock.server("a", now.plusSeconds(90));
        assertNull(clock.next(now.plusSeconds(90)));
    }

    @Test
    void leastRecentlyVisitedAndOrdering() {
        for (int i = 0; i < 9; i++) {
            clock.server("s" + i, now);
            clock.kill(ASHFANG, Source.KILL_LINE, now);
        }
        clock.server("s1", now);
        clock.kill(BLADESOUL, Source.KILL_LINE, now.plusSeconds(5));
        assertEquals(ASHFANG, clock.next(now.plusSeconds(5)));
        clock.warning(MAGE_OUTLAW, now.plusSeconds(6));
        assertEquals(MAGE_OUTLAW, clock.next(now.plusSeconds(6)));
        clock.configure(15, Set.of(BLADESOUL), now.plusSeconds(6));
        assertEquals(BLADESOUL, clock.next(now.plusSeconds(6)));
        clock.server("s0", now.plusSeconds(7));
        assertEquals(State.UNKNOWN, clock.reading(ASHFANG, now.plusSeconds(7)).state());
    }
}
