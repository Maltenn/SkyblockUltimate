package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class BudgetLimitTest {
    @Test
    void namesTheOwnerTheWorkAndTheLimit() {
        var greedy = new CostMeter.Cost(Id.of("test.greedy"), 10, 1_000, 10 * 600);
        var modest = new CostMeter.Cost(Id.of("test.modest"), 10, 1_000, 10 * 400);
        List<String> over = Budget.over(new Bench.Shares(Map.of("tick", 10L), Map.of("tick", List.of(greedy, modest))));
        assertEquals(1, over.size());
        assertTrue(over.getFirst().startsWith("test.greedy, each \"tick\""), over.getFirst());
        assertTrue(over.getFirst().endsWith("600 bytes of 500"), over.getFirst());
    }

    private static List<String> tick(int micros, int bytes, double slowness) {
        return Budget.over(new Bench.Shares(Map.of("tick", 10L),
                Map.of("tick", List.of(new CostMeter.Cost(Id.of("test.one"), 10, micros * 10_000L, bytes * 10L))), slowness));
    }

    @Test
    void aSlowMachineGetsMoreTimeButNoMoreBytes() {
        assertEquals(1, tick(100, 100, 1).size());
        assertEquals(List.of(), tick(100, 100, 2));
        assertEquals(1, tick(130, 100, 2).size(), "slower than the machine explains");
        assertEquals(1, tick(10, 600, Pace.MOST).size());
        assertEquals(1, tick(1_000, 100, Pace.MOST).size(), "a disaster is one on every machine");
    }

    @Test
    void aFastMachineKeepsTheLimits() {
        assertEquals(1, Pace.slowness(1));
        assertEquals(Pace.MOST, Pace.slowness(1e9));
        assertTrue(new Pace().slowness() >= 1);
    }

    @Test
    void onlyWhoIsSlowTwiceIsOverBudget() {
        var calm = new Bench.Shares(Map.of("tick", 10L), Map.of("tick", List.of(new CostMeter.Cost(Id.of("test.one"), 10, 10_000, 100))));
        var paused = new Bench.Shares(Map.of("tick", 10L), Map.of("tick", List.of(new CostMeter.Cost(Id.of("test.one"), 10, 9_000_000, 100))));
        assertEquals(List.of(), Budget.over(Bench.lookedAt(look -> look == 0 ? paused : calm)));
        assertEquals(1, Budget.over(Bench.lookedAt(look -> paused)).size());
    }
}
