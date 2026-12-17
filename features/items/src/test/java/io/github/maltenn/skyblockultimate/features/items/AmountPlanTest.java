package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.AmountPlan.Mode.INSTANT;
import static io.github.maltenn.skyblockultimate.features.items.AmountPlan.Mode.ORDER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.SignSuggestions.Suggestion;
import java.util.List;
import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;

class AmountPlanTest {
    private AmountPlan instant(long purse, long reserve, long space) {
        return AmountPlan.plan(INSTANT, purse, reserve, OptionalDouble.of(100), 4, 64, space, Long.MAX_VALUE, 0)
                .orElseThrow();
    }

    @Test
    void holdsBackReserveAndQuoteMargin() {
        var p = instant(500_000, 0, 5000);
        assertEquals(4807, p.max());
        assertEquals("purse", p.limit());
        assertEquals(499_928, p.costAtMax());
        assertEquals(72, p.purseAfter());
        assertEquals(1, instant(500_000, 499_896, 5000).max());
        assertEquals(0, instant(10, 20, 5000).affordable());
        assertEquals(0, instant(103, 0, 5000).max());
        assertTrue(instant(103, 0, 5000).choices("max,1", 1000).isEmpty());
        assertTrue(AmountPlan.plan(INSTANT, 1, 0, OptionalDouble.empty(), 4, 64, 10, 10, 0).isEmpty());
        assertTrue(AmountPlan.plan(INSTANT, -1, 0, OptionalDouble.of(1), 4, 64, 10, 10, 0).isEmpty());
    }

    @Test
    void orderIgnoresSpaceAndMargin() {
        for (int stack : List.of(1, 64)) {
            long cap = stack == 1 ? 256 : 71_680;
            var p = AmountPlan.plan(ORDER, 100_000, 0, OptionalDouble.of(1), 4, stack, 0, cap, 0).orElseThrow();
            assertEquals(cap, p.max());
            assertEquals("cap", p.limit());
            assertEquals(1, p.unitPrice());
            assertTrue(p.choices("space", 0).isEmpty());
        }
    }

    @Test
    void choicesKeepFirstLabelAndClampBeforeDeduplication() {
        var p = instant(500_000, 0, 2240);
        assertEquals("space", p.limit());
        assertEquals(2240, p.max());
        var choices = p.choices("max,space,half,stack,160,9999,0,bad,64", 0);
        assertEquals(List.of("Max 2,240", "Half 1,120", "1 stack 64", "160"),
                choices.stream().map(AmountPlan.Choice::label).toList());
        choices.forEach(c -> new Suggestion(Long.toString(c.amount()), c.label()));
        assertEquals(6, p.choices("1,2,3,4,5,6,7", 1000).size());
        assertEquals("Fill 2,240", p.choices("space", 0).getFirst().label());
        assertEquals(1, instant(104, 0, 20).choices("stack", 0).getFirst().amount());
    }

    @Test
    void budgetUsesActualUnitPrice() {
        var p = AmountPlan.plan(ORDER, 1_000_000, 0, OptionalDouble.of(1600), 0, 64, 0, 71680, 0).orElseThrow();
        assertEquals(new AmountPlan.Choice("Budget 500k → 312", 312, 499200),
                p.choices("max", 500_000).getLast());
    }
}
