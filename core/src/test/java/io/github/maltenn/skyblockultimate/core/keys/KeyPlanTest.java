package io.github.maltenn.skyblockultimate.core.keys;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class KeyPlanTest {
    private final KeyPlan plan = new KeyPlan(List.of(), "/is")
            .with(KeyVariant.parse("x > 0 do pv"))
            .with(KeyVariant.parse("(x >= 0 or shift) and not alt do wardrobe"));

    @Test
    void priorityAndFallback() {
        assertEquals("pv", plan.choose(name -> 1).orElseThrow().command());
        assertEquals("wardrobe", plan.moved(2, 1).choose(name -> name.equals("x") ? 1 : null)
                .orElseThrow().command());
        assertEquals(new KeyPlan.Choice(0, "is"), plan.choose(name -> null).orElseThrow());
        assertTrue(KeyPlan.EMPTY.with(KeyVariant.parse("missing == 1 do is")).choose(name -> null).isEmpty());
        // Shared Expression treats exactly one missing operand as unequal.
        assertTrue(KeyPlan.EMPTY.with(KeyVariant.parse("missing != 1 do is")).choose(name -> null).isPresent());
        assertEquals(1, plan.without(1).variants().size());
        assertThrows(IllegalArgumentException.class, () -> plan.moved(1, 3));
        assertThrows(IllegalArgumentException.class, () -> plan.without(0));
    }

    @Test
    void exactlyOneResultAcrossOverlappingRanges() {
        for (int x = -500; x <= 500; x++) {
            int value = x;
            var choice = plan.choose(name -> name.equals("x") ? value : null);
            assertEquals(x > 0 ? 1 : x == 0 ? 2 : 0, choice.orElseThrow().variant());
            assertEquals(1, choice.stream().count());
        }
    }

    @Test
    void capsVariants() {
        KeyPlan full = new KeyPlan(java.util.Collections.nCopies(8, plan.variants().getFirst()), "");
        assertThrows(IllegalArgumentException.class, () -> full.with(plan.variants().getFirst()));
    }
}
