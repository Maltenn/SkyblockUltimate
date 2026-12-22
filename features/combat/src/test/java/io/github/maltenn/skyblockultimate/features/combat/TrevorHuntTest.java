package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.List;

class TrevorHuntTest {
    private final Instant start = Instant.EPOCH;
    private TrevorHunt hunt = new TrevorHunt();

    @Test
    void endingsAndCooldown() {
        for (String how : List.of("killed", "died", "returned", "timeout")) {
            hunt.begin(start, "TRACKABLE", "Oasis");
            long pelts = how.equals("killed") || how.equals("died") ? 3 : 0;
            assertEquals(new TrevorHunt.End("Trackable", "Oasis", how, pelts, 8),
                    hunt.finish(start.plusSeconds(8), how, pelts, 20));
            assertFalse(hunt.hunting());
            assertNull(hunt.finish(start.plusSeconds(9), "returned", 0, 20));
            assertEquals(12, hunt.readyIn(start.plusSeconds(8), 20));
            assertFalse(hunt.ready(start.plusSeconds(19), 20));
            assertTrue(hunt.ready(start.plusSeconds(20), 20));
            assertFalse(hunt.ready(start.plusSeconds(21), 20));
        }
    }

    @Test
    void priorityAndLostWidget() {
        hunt.begin(start, "ELUSIVE", "Oasis");
        hunt.tab(start.plusSeconds(3), "4m12s", "Mushroom Gorge");
        assertEquals(252L, hunt.seconds);
        hunt.sidebar(start.plusSeconds(5), "Desert Settlement");
        assertEquals("Oasis", hunt.zone);
        hunt.reconcile(start.plusSeconds(6));
        assertEquals("Mushroom Gorge", hunt.zone);
        hunt.tab(start.plusSeconds(7), null, "");
        assertEquals("Desert Settlement", hunt.zone);
        assertFalse(hunt.gone(start.plusSeconds(16)));
        hunt.tab(start.plusSeconds(16), "2m", "");
        assertEquals(120L, hunt.seconds);
        assertFalse(hunt.gone(start.plusSeconds(17)));
        hunt.tab(start.plusSeconds(18), null, "");
        assertTrue(hunt.gone(start.plusSeconds(28)));
        assertEquals("gone", hunt.finish(start.plusSeconds(28), "gone", 0, 20).how());
        assertFalse(hunt.ready(start.plusSeconds(30), 20));
        hunt.tab(start.plusSeconds(31), "1m", "Oasis");
        assertTrue(hunt.baseline());
    }

    @Test
    void travelAndBaselines() {
        hunt.begin(start, "ELUSIVE", "Oasis");
        hunt.finish(start.plusSeconds(1), "returned", 0, 20);
        hunt = new TrevorHunt();
        assertFalse(hunt.ready(start.plusSeconds(20), 20));
        hunt.tab(start, "unknown", "");
        assertTrue(hunt.baseline());
        assertNull(hunt.seconds);
        hunt.tab(start, "12s", "");
        assertEquals(12L, hunt.seconds);
        hunt.finish(start.plusSeconds(5), "timeout", 0, 20);
        assertFalse(hunt.ready(start.plusSeconds(20), 20));
        hunt = new TrevorHunt();
        hunt.sidebar(start, "Oasis");
        assertTrue(hunt.baseline());
        assertEquals("Oasis", hunt.zone);
    }
}
