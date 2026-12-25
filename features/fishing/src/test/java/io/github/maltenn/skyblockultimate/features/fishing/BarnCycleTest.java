package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class BarnCycleTest {
    private static final Instant START = Instant.EPOCH;
    private final BarnCycle cycle = new BarnCycle();

    static RareCreature creature(boolean own, long first, long left) {
        return new RareCreature(SeaCreatureCatalog.byKey("sea_walker").orElseThrow(), own,
                START.plusSeconds(first), OptionalLong.empty(), left, 2, Optional.empty(), 0);
    }

    private RareCreatures.Ended end(boolean own, String reason) {
        return new RareCreatures.Ended(creature(own, 0, 0).species(), own, reason, START, Optional.empty(),
                Optional.empty(), START.plusSeconds(10), true, OptionalLong.empty());
    }

    @Test
    void firstSnapshotAndOldest() {
        var other = creature(false, 0, 1);
        var young = creature(true, 5, 40);
        cycle.update(List.of(other), List.of(), START);
        assertEquals(1, cycle.others());
        assertTrue(cycle.since().isEmpty());
        assertTrue(cycle.despawnIn().isEmpty());
        cycle.clear();
        cycle.update(List.of(young, other, creature(true, 2, 37)), List.of(), START.plusSeconds(6));
        assertTrue(cycle.lowerBound());
        assertEquals(4, cycle.since().orElseThrow());
        assertEquals(37, cycle.despawnIn().orElseThrow());
        assertEquals(3, cycle.total());
        cycle.update(List.of(creature(true, 7, 50)), List.of(), START.plusSeconds(8));
        assertFalse(cycle.lowerBound());
        assertEquals(1, cycle.oldestOwnSeconds(START.plusSeconds(8)).orElseThrow());
        assertEquals(6, cycle.since().orElseThrow());
    }

    @Test
    void graceHistoryAndReset() {
        cycle.update(List.of(), List.of(), START);
        var one = creature(true, 1, 50);
        cycle.update(List.of(one, one), List.of(), START.plusSeconds(1));
        assertFalse(cycle.lowerBound());
        cycle.update(List.of(), List.of(end(true, "killed"), end(true, "despawned"),
                end(false, "killed"), end(true, "gone")), START.plusSeconds(10));
        cycle.update(List.of(), List.of(), START.plusSeconds(12));
        assertEquals(0, cycle.cycles());
        cycle.update(List.of(creature(true, 12, 60)), List.of(), START.plusSeconds(12));
        cycle.update(List.of(), List.of(), START.plusSeconds(15));
        cycle.update(List.of(), List.of(), START.plusSeconds(18));
        assertEquals(new BarnCycle.Result(14, 1, 1, 2, 2, START.plusSeconds(15)), cycle.last());
        assertTrue(cycle.since().isEmpty());
        cycle.update(List.of(creature(true, 20, 60)), List.of(), START.plusSeconds(20));
        cycle.update(List.of(), List.of(), START.plusSeconds(24));
        cycle.update(List.of(), List.of(), START.plusSeconds(27));
        assertEquals(2, cycle.cycles());
        assertEquals(9, cycle.average());
        cycle.clear();
        assertEquals(0, cycle.cycles());
        assertTrue(cycle.since().isEmpty());
    }
}
