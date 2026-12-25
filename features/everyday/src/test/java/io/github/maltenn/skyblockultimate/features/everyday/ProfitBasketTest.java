package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.core.item.RecipeRegistry;
import io.github.maltenn.skyblockultimate.features.everyday.ProfitBasket.Move;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProfitBasketTest {
    private final ProfitBasket basket = new ProfitBasket(0);

    @Test void windowIncludesBoundary() {
        assertFalse(basket.inWindow(0, 30));
        basket.lastMatch = 4000;
        assertTrue(basket.inWindow(34000, 30));
        assertFalse(basket.inWindow(34001, 30));
    }

    @Test void recipeRatioAndFallback() {
        var recipes = new RecipeRegistry(Runnable::run);
        var raw = new Move("ORE", "Ore", -160);
        var gain = new Move("BAR", "Bar", 2);
        assertNull(ProfitBasket.product(raw, List.of(gain), recipes));
        assertEquals("ENCHANTED_ORE", ProfitBasket.product(raw, List.of(
                new Move("ENCHANTED_ORE", "Enchanted Ore", 1)), recipes));
        recipes.load(() -> List.of(new Recipe("bar", RecipeKind.CRAFTING,
                List.of(new RecipeStack("ORE", 40, 0), new RecipeStack("ORE", 40, 1)),
                List.of(new RecipeStack("BAR", 1, 0)), 0, Optional.empty(), Optional.empty(), Optional.empty())));
        assertEquals("BAR", ProfitBasket.product(raw, List.of(gain, raw), recipes));
        assertNull(ProfitBasket.product(raw, List.of(new Move("BAR", "Bar", 3)), recipes));
        assertNull(ProfitBasket.product(raw, List.of(new Move("ENCHANTED_ORE", "Enchanted Ore", 1)), recipes));
    }

    @Test void correctionWithoutCreditAndOldSales(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH);
        var tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("mine"));
        var gain = new Move("ORE", "Ore", 12);
        var loss = new Move("ORE", "Ore", -20);
        assertEquals(12, basket.apply(tracker, 4000, gain, PickupBook.Source.INVENTORY, true, false));
        assertEquals(-12, basket.apply(tracker, 34000, loss, PickupBook.Source.SACK, false, false));
        assertEquals(12, basket.apply(tracker, 40000, gain, PickupBook.Source.INVENTORY, true, false));
        assertEquals(0, basket.apply(tracker, 60000, loss, PickupBook.Source.INVENTORY, true, false));
        assertEquals(-12, basket.apply(tracker, 61000, loss, PickupBook.Source.SACK, true, true));
        assertEquals(0, tracker.total("ORE"));
    }
}
