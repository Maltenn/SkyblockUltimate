package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class CatchJoinTest {
    private final CatchJoin join = new CatchJoin();
    private final Instant start = Instant.EPOCH;
    private final Instant later = start.plusMillis(1500);

    @Test
    void droneInEitherOrder() {
        join.treasure(TreasureGrade.GOOD, start);
        join.seaCreature(start.plusMillis(300));
        assertTrue(join.poll(start.plusMillis(900)).isEmpty());
        assertEquals(CatchJoin.Kind.TREASURE, join.poll(later).orElseThrow().kind());
        assertTrue(join.poll(later).isEmpty());
        join.seaCreature(start);
        join.treasure(TreasureGrade.GREAT, start.plusMillis(300));
        assertEquals(TreasureGrade.GREAT, join.poll(later).orElseThrow().grade());
    }

    @Test
    void separateCatches() {
        join.seaCreature(start);
        assertEquals(CatchJoin.Kind.SEA_CREATURE, join.trophy(later).orElseThrow().kind());
        assertEquals(CatchJoin.Kind.TROPHY, join.poll(later.plusSeconds(2)).orElseThrow().kind());
    }

    @Test
    void reels() {
        join.reel(start, true, true);
        assertEquals(CatchJoin.Kind.PLAIN, join.poll(later).orElseThrow().kind());
        join.reel(start, false, true);
        assertTrue(join.poll(later).isEmpty());
        join.reel(start, false, false);
        assertEquals(CatchJoin.Kind.PLAIN, join.poll(later).orElseThrow().kind());
        join.reel(start, true, true);
        join.treasure(TreasureGrade.GOOD, start.plusMillis(400));
        assertEquals(CatchJoin.Kind.TREASURE, join.poll(later).orElseThrow().kind());
    }
}
