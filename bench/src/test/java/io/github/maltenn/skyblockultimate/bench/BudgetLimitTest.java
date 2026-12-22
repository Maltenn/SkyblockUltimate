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
        var greedy = new CostMeter.Cost(Id.of("test.greedy"), 10, 1_000, 10 * 2_500);
        var modest = new CostMeter.Cost(Id.of("test.modest"), 10, 1_000, 10 * 1_500);
        List<String> over = Budget.over(new Bench.Shares(Map.of("tick", 10L), Map.of("tick", List.of(greedy, modest))));
        assertEquals(1, over.size());
        assertTrue(over.getFirst().startsWith("test.greedy, each \"tick\""), over.getFirst());
        assertTrue(over.getFirst().endsWith("2,500 bytes of 2,000"), over.getFirst());
    }
}
