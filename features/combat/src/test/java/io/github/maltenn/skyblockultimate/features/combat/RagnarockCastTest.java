package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.RagnarockCast.Kind.*;
import static io.github.maltenn.skyblockultimate.features.combat.RagnarockCast.Phase.ACTIVE;
import static io.github.maltenn.skyblockultimate.features.combat.RagnarockCast.Phase.IDLE;
import static io.github.maltenn.skyblockultimate.features.combat.RagnarockCast.Phase.CHANNEL;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.combat.RagnarockCast.Change;
import java.util.List;
import org.junit.jupiter.api.Test;

class RagnarockCastTest {
    private final RagnarockCast cast = new RagnarockCast();

    RagnarockCastTest() {
        cast.configure(3000, 10000, 500);
    }

    @Test
    void deadlinesAndSingleEdges() {
        cast.cast(0, 150);
        assertEquals(CHANNEL, cast.phase());
        assertEquals(.5f, cast.progress(1750));
        assertTrue(cast.advance(3499).isEmpty());
        assertEquals(List.of(new Change(ACTIVE_STARTED)), cast.advance(3500));
        assertEquals(ACTIVE, cast.phase());
        assertEquals(10, cast.secondsLeft(3501));
        assertTrue(cast.advance(100).isEmpty());
        assertTrue(cast.advance(13499).isEmpty());
        assertEquals(List.of(new Change(ENDED)), cast.advance(13500));
        assertEquals(IDLE, cast.phase());
        assertTrue(cast.advance(14000).isEmpty());
        assertEquals(1, cast.successes());
        assertEquals(150, cast.strength());
    }

    @Test
    void duplicateCastsAndStrayCancels() {
        assertTrue(cast.cancelled(0).isEmpty());
        cast.cast(100, 120);
        cast.cast(200, 180);
        assertEquals(1, cast.casts());
        assertEquals(120, cast.strength());
        assertEquals(List.of(new Change(CANCELLED)), cast.cancelled(1350));
        assertEquals(1.25, cast.afterSeconds());
        assertTrue(cast.cancelled(1500).isEmpty());
        assertTrue(cast.advance(5000).isEmpty());
        assertEquals(RagnarockCast.Phase.CANCELLED, cast.phase());
        assertTrue(cast.advance(6350).isEmpty());
        assertEquals(IDLE, cast.phase());
        assertEquals(1, cast.cancels());
        assertEquals(0, cast.successes());
    }

    @Test
    void reconfigureRecastAndLateCorrection() {
        cast.cast(0, 120);
        cast.configure(1000, 2000, 200);
        cast.advance(1200);
        assertEquals(2, cast.secondsLeft(1200));
        assertTrue(cast.cancelled(1401).isEmpty());
        assertEquals(List.of(new Change(ENDED)), cast.cast(1500, 180));
        assertEquals(CHANNEL, cast.phase());
        cast.advance(2700);
        assertEquals(List.of(new Change(CANCELLED)), cast.cancelled(2800));
        assertEquals(120, cast.strength());
        assertEquals(2, cast.casts());
        assertEquals(1, cast.successes());
        assertEquals(1, cast.cancels());
        cast.clear();
        assertEquals(IDLE, cast.phase());
        assertEquals(0, cast.casts() + cast.successes() + cast.cancels());
        assertEquals(-1, cast.strength());
    }

    @Test
    void theBarSetsTheEdges() {
        assertFalse(cast.channelling());
        cast.cast(0, 150);
        assertTrue(cast.channelling());
        assertTrue(cast.advance(3500).isEmpty(), "the bar still counts, so the timer waits");
        assertEquals(List.of(new Change(ACTIVE_STARTED)), cast.completed(3700));
        assertTrue(cast.completed(3800).isEmpty());
        assertEquals(10, cast.secondsLeft(3700));
        assertTrue(cast.advance(13699).isEmpty());
        assertEquals(List.of(new Change(ENDED)), cast.advance(13700));
        assertTrue(cast.completed(13800).isEmpty(), "words that stay on the bar do not start a buff");
        assertEquals(1, cast.successes());
    }

    @Test
    void aLateWordCorrectsTheGuessAndAMissingOneFallsBack() {
        cast.cast(0, 150);
        cast.advance(3500);
        assertTrue(cast.completed(4000).isEmpty());
        assertTrue(cast.advance(13999).isEmpty());
        assertEquals(List.of(new Change(ENDED)), cast.advance(14000));
        cast.cast(20000, 150);
        cast.channelling();
        assertEquals(List.of(new Change(ACTIVE_STARTED)), cast.advance(24500));
        assertEquals(2, cast.successes());
    }
}
