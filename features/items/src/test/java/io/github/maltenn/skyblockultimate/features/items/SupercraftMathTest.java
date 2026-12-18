package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SupercraftReading.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class SupercraftMathTest {
    private static Ingredient ingredient(String id, long have, long need) {
        return new Ingredient(id, Optional.of(id), need, OptionalLong.of(have), Source.GAME, OptionalLong.empty());
    }

    private static Reading recipe(Ingredient... inputs) {
        return new Reading("Result", Optional.empty(), 4, List.of(inputs), OptionalLong.empty(), false);
    }

    private static SupercraftMath.Plan plan(Ingredient... inputs) {
        return SupercraftMath.plan(recipe(inputs), Map.of(), Map.of(), (id, name) -> OptionalLong.empty());
    }

    @Test
    void limitingStackDeterminesOutputAndLeftovers() {
        var dust = ingredient("DUST", 177889, 32);
        var plan = plan(ingredient("OTHER", 6000, 1), dust);
        assertEquals(5559, plan.maxCrafts().orElseThrow());
        assertEquals(22236, plan.maxItems().orElseThrow());
        assertEquals(dust, plan.limit().orElseThrow());
        assertEquals(1, plan.details().getLast().leftover().orElseThrow());
        assertEquals(Map.of(dust, 31L), plan.shortForNext());
    }

    @Test
    void firstTiedIngredientWinsButBothShortagesMustBePriced() {
        var a = ingredient("A", 7, 3);
        var b = ingredient("B", 9, 4);
        var plan = plan(a, b);
        assertEquals(a, plan.limit().orElseThrow());
        assertEquals(Map.of(a, 2L, b, 3L), plan.shortForNext());
        var prices = new FixedPrices().bazaar("A", 5, 1);
        assertTrue(SupercraftMath.nextCost(plan, prices).isEmpty());
        prices.bazaar("B", 2, 1);
        assertEquals(16, SupercraftMath.nextCost(plan, prices).orElseThrow());
    }

    @Test
    void zeroIsKnownAndMissingIsUnknown() {
        var zero = plan(ingredient("A", 0, 32));
        assertEquals(0, zero.maxCrafts().orElseThrow());
        assertEquals(32, zero.totalShort());
        var missing = new Ingredient("Dust", Optional.of("A"), 32, OptionalLong.empty(),
                Source.UNKNOWN, OptionalLong.empty());
        assertTrue(plan(missing).maxCrafts().isEmpty());
        var estimate = SupercraftMath.plan(recipe(missing), Map.of("A", 14L), Map.of(), (id, n) -> OptionalLong.of(50));
        assertTrue(estimate.estimate());
        assertEquals(2, estimate.maxCrafts().orElseThrow());
    }

    @Test
    void hugeCountsSaturateWithoutWrappingTheNextCraft() {
        var plan = plan(ingredient("A", Long.MAX_VALUE, 1));
        assertEquals(Long.MAX_VALUE, plan.maxCrafts().orElseThrow());
        assertEquals(Long.MAX_VALUE, plan.maxItems().orElseThrow());
        assertEquals(1, plan.totalShort());
        assertEquals(Long.MAX_VALUE, plan(ingredient("A", 0, Long.MAX_VALUE), ingredient("B", 0, 2)).totalShort());
    }
}
