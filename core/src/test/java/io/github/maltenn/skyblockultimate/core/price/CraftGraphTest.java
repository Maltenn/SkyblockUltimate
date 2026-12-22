package io.github.maltenn.skyblockultimate.core.price;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.price.CraftQuote.Route;
import io.github.maltenn.skyblockultimate.core.item.RecipeRegistry;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;

class CraftGraphTest {
    private final RecipeRegistry recipes = new RecipeRegistry(Runnable::run);
    private final Map<String, Double> buy = new HashMap<>();
    private Valuation mode = Valuation.MARKET;
    private int reads;
    private final CraftGraph graph = new CraftGraph(recipes, new Prices() {
        public Valuation valuation() { return mode; }
        public OptionalDouble bazaarBuy(String key) {
            reads++;
            return buy.containsKey(key) ? OptionalDouble.of(buy.get(key)) : OptionalDouble.empty();
        }
        public OptionalDouble bazaarSell(String key) { return OptionalDouble.of(3); }
        public OptionalDouble lowestBin(String key) {
            return key.equals("AH") ? OptionalDouble.of(20) : OptionalDouble.empty();
        }
        public Optional<CleanBin> cleanBin(String key) {
            return key.equals("AH") ? Optional.of(new CleanBin(30, 1)) : Optional.empty();
        }
        public OptionalDouble npcSell(String id) { return OptionalDouble.of(1); }
        public String priceKey(SkyblockItem item) { return item.id(); }
        public OptionalDouble value(SkyblockItem item) { return OptionalDouble.empty(); }
        public Optional<Instant> bazaarUpdated() { return Optional.empty(); }
        public Optional<Instant> lowestBinUpdated() { return Optional.empty(); }
    });

    private static Recipe row(String key, int count, String part, long amount) {
        return new Recipe(key + part, RecipeKind.CRAFTING, List.of(new RecipeStack(part, amount, 0)),
                List.of(new RecipeStack(key, count, 0)), 0, Optional.empty(), Optional.empty(), Optional.empty());
    }

    @Test void twoLevelsDepthAndCheaperIntermediate() {
        recipes.load(() -> List.of(row("ENCHANTED_DIAMOND_BLOCK", 1, "ENCHANTED_DIAMOND", 160),
                row("ENCHANTED_DIAMOND", 1, "DIAMOND", 160)));
        buy.put("DIAMOND", 2.0);
        String key = "ENCHANTED_DIAMOND_BLOCK";
        assertEquals(51200, graph.quote(key).orElseThrow().unitCost());
        graph.configure(false, 1, true);
        assertTrue(graph.quote(key).isEmpty());
        buy.put("ENCHANTED_DIAMOND", 100.0);
        graph.configure(false, 6, true);
        assertEquals(Map.of("ENCHANTED_DIAMOND", 160L), graph.rawMaterials(key, 1));
        assertEquals(Route.INSTANT_BUY, graph.quote("ENCHANTED_DIAMOND").orElseThrow().route());
    }

    @Test void batchesAndRepeatedSlots() {
        recipes.load(() -> List.of(new Recipe("batch", RecipeKind.CRAFTING,
                List.of(new RecipeStack("A", 2, 0), new RecipeStack("A", 3, 1)),
                List.of(new RecipeStack("B", 4, 0)), 0, Optional.empty(), Optional.empty(), Optional.empty())));
        buy.put("A", 2.0);
        var q = graph.quote("B").orElseThrow();
        assertEquals(2.5, q.unitCost());
        assertEquals(1.25, q.parts().getFirst().count());
        assertEquals(Map.of("A", 10L), graph.rawMaterials("B", 5));
    }

    @Test void cyclesCanOnlyEndAtPurchases() {
        recipes.load(() -> List.of(row("A", 1, "B", 1), row("B", 1, "A", 1)));
        assertTrue(graph.quote("A").isEmpty());
        buy.put("A", 7.0);
        graph.invalidate();
        assertEquals(7, graph.quote("B").orElseThrow().unitCost());
        assertEquals(Map.of("A", 1L), graph.rawMaterials("B", 1));
    }

    @Test void missingAndCheapestCompleteAlternative() {
        recipes.load(() -> List.of(row("A", 1, "X", 1), row("A", 1, "Y", 2), row("A", 1, "Z", 1)));
        assertTrue(graph.quote("A").isEmpty());
        buy.put("X", 10.0);
        buy.put("Y", 3.0);
        graph.invalidate();
        var q = graph.quote("A").orElseThrow();
        assertEquals(6, q.unitCost());
        assertTrue(q.rough());
        assertEquals("AY", q.recipeId().orElseThrow());
    }

    @Test void forgeCoinsTimeNpcAndKat() {
        recipes.load(() -> List.of(new Recipe("forge", RecipeKind.FORGE, List.of(new RecipeStack("AH", 2, 0)),
                List.of(new RecipeStack("B", 1, 0)), 50, Optional.of(Duration.ofHours(3)),
                Optional.empty(), Optional.of("Level 5")),
                new Recipe("shop", RecipeKind.NPC_SHOP, List.of(), List.of(new RecipeStack("AH", 1, 0)),
                        40, Optional.empty(), Optional.empty(), Optional.empty()),
                new Recipe("kat", RecipeKind.KAT_UPGRADE, List.of(), List.of(new RecipeStack("B", 1, 0)),
                        1, Optional.empty(), Optional.empty(), Optional.empty())));
        var q = graph.quote("B").orElseThrow();
        assertEquals(110, q.unitCost());
        assertEquals(Duration.ofHours(3), q.time().orElseThrow());
        assertEquals(Route.AUCTION, q.parts().getFirst().route());
        mode = Valuation.NPC;
        assertEquals(130, graph.quote("B").orElseThrow().unitCost());
        assertEquals(Route.NPC_SHOP, graph.quote("AH").orElseThrow().route());
        assertTrue(graph.quote("OTHER").isEmpty());
        graph.configure(false, 6, false);
        assertTrue(graph.quote("B").isEmpty());
    }

    @Test void memoAndBuyMode() {
        buy.put("A", 10.0);
        var first = graph.quote("A").orElseThrow();
        assertSame(first, graph.quote("A").orElseThrow());
        assertEquals(1, reads);
        recipes.load(() -> List.of(row("B", 1, "A", 2)));
        assertNotSame(first, graph.quote("A").orElseThrow());
        graph.configure(true, 6, true);
        assertEquals(3, graph.quote("A").orElseThrow().unitCost());
        assertEquals(Route.BUY_ORDER, graph.quote("A").orElseThrow().route());
    }

    @Test void boundedEvenWhenManyAlternativesFail() {
        var rows = new ArrayList<Recipe>();
        for (int i = 0; i < 600; i++) rows.add(row("A", 1, "X" + i, 1));
        recipes.load(() -> rows);
        assertTrue(graph.quote("A").isEmpty());
        assertEquals(512, reads);
    }
}
