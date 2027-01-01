package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.ForgeTime;
import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.RecipeStack;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.BazaarBook;
import io.github.maltenn.skyblockultimate.api.price.PricePoint;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.core.item.RecipeRegistry;
import io.github.maltenn.skyblockultimate.core.price.CraftGraph;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Which crafts the recipe book says pay, and which numbers it does not believe. Tax is 1.25%. */
class RecipeBookProfitTest {
    private ReplayHarness game;
    private FixedPrices prices;

    @BeforeEach void setup(@TempDir Path dir) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(dir, () -> Instant.EPOCH, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> f.id().equals(RecipeBook.ID)).toList()));
        prices = game.prices();
    }

    private static Recipe craft(String key, int count, RecipeStack... inputs) {
        return new Recipe(key, RecipeKind.CRAFTING, List.of(inputs), List.of(new RecipeStack(key, count, 0)), 0,
                Optional.empty(), Optional.empty(), Optional.empty());
    }

    private static Recipe forge(String key, Duration time, String need, RecipeStack... inputs) {
        return new Recipe(key, RecipeKind.FORGE, List.of(inputs), List.of(new RecipeStack(key, 1, 0)), 0,
                Optional.of(time), Optional.empty(), Optional.ofNullable(need));
    }

    private static RecipeStack of(String key, int count) { return new RecipeStack(key, count, 0); }

    /** Best offer, best order, how many stand at each, and how many change hands a day on either side. */
    private void trade(String key, double offer, double order, long amount, long day) {
        prices.bazaar(key, offer, order);
        prices.bazaarBook(key, new BazaarBook(List.of(new BazaarBook.Level(order, amount, 1)),
                List.of(new BazaarBook.Level(offer, amount, 1)), day * 7, day * 7, Instant.EPOCH));
    }

    private Map<String, RecipeBookProfit.Row> list(RecipeKind kind, boolean orders, Recipe... rows) {
        var recipes = new RecipeRegistry(Runnable::run);
        recipes.load(() -> List.of(rows));
        var details = new RecipeBookDetails(recipes, prices, new CraftGraph(recipes, prices), game.kernel().settings(),
                game.session().values(), match -> false);
        return RecipeBookProfit.list(recipes.all().stream().filter(r -> !r.inputs().isEmpty())
                .map(r -> r.outputs().getFirst().key()).distinct().toList(), details, kind, orders);
    }

    @Test void profitIsAfterTaxAndForWhatSellsADay() {
        trade("ORE", 100, 90, 1_000_000, 1_000_000);
        trade("BAR", 3000, 2000, 1_000_000, 700);
        var row = list(RecipeKind.CRAFTING, false, craft("BAR", 1, of("ORE", 10))).get("BAR");
        // 70 of the 700 a day; each sells for 2,000 less 25 tax and costs 1,000.
        assertEquals(70, row.times());
        assertEquals(70 * 975.0, row.profit(), 0.01);
        assertEquals(List.of("Profit 68.3k with 70 crafts", "Each costs 1k, profit 975", "700 sold a day"), row.lore());
        row = list(RecipeKind.CRAFTING, true, craft("BAR", 1, of("ORE", 10))).get("BAR");
        assertEquals(70 * (3000 * 0.9875 - 901), row.profit(), 0.01, "own offer, own orders 0.1 above the best");
        assertEquals("700 bought a day", row.lore().getLast());
        assertTrue(row.lore().getFirst().startsWith("Profit up to "), row.lore().toString());
    }

    @Test void openOrdersEndTheProfit() {
        trade("ORE", 100, 90, 1_000_000, 10_000_000);
        prices.bazaar("BAR", 90_000, 50_000).bazaarBook("BAR", new BazaarBook(
                List.of(new BazaarBook.Level(50_000, 3, 1), new BazaarBook.Level(500, 100_000, 9)),
                List.of(new BazaarBook.Level(90_000, 5, 1)), 7_000_000, 7_000_000, Instant.EPOCH));
        var row = list(RecipeKind.CRAFTING, false, craft("BAR", 1, of("ORE", 10))).get("BAR");
        assertEquals(3, row.times(), "the fourth would sell for 500");
        assertEquals(3 * (50_000 * 0.9875 - 1000), row.profit(), 0.01);
    }

    @Test void aHopeIsNoPrice() {
        trade("ORE", 100, 90, 1_000_000, 1_000_000);
        trade("BAR", 300_000, 100, 1_000_000, 100_000);
        assertTrue(list(RecipeKind.CRAFTING, true, craft("BAR", 1, of("ORE", 10))).isEmpty(), "an offer far above every order");
        trade("BAR", 3000, 2000, 1_000_000, 100_000);
        var day = Duration.ofDays(3);
        prices.bazaarHistory("BAR", day, IntStream.range(0, 6)
                .mapToObj(i -> new PricePoint(Instant.EPOCH.plusSeconds(i), 910, 890)).toList());
        assertTrue(list(RecipeKind.CRAFTING, true, craft("BAR", 1, of("ORE", 10))).isEmpty(), "three times its usual price");
        trade("BAR", 3000, 2000, 1_000_000, 5);
        assertTrue(list(RecipeKind.CRAFTING, false, craft("BAR", 1, of("ORE", 10))).isEmpty(), "nobody buys it");
        trade("BAR", 1030, 1025, 1_000_000, 1_000_000);
        assertTrue(list(RecipeKind.CRAFTING, false, craft("BAR", 1, of("ORE", 10))).isEmpty(), "1.2% is gone in minutes");
    }

    @Test void onlySoldOnTheBazaarButPartsMayComeFromAuctionsAndShops() {
        trade("BAR", 40_000, 30_000, 1_000_000, 100_000);
        var made = craft("BAR", 1, of("HEAD", 1));
        prices.lowestBin("HEAD", 5000);
        assertTrue(list(RecipeKind.CRAFTING, false, made).isEmpty(), "one listing nobody counted");
        prices.cleanBin("HEAD", 5000, 3);
        assertTrue(list(RecipeKind.CRAFTING, false, made).isEmpty());
        prices.cleanBin("HEAD", 5000, 9).averageBin("HEAD", 8000, 8000);
        var row = list(RecipeKind.CRAFTING, false, made).get("BAR");
        assertEquals(4, row.times());
        assertEquals(32_000, row.cost(), "at what it usually costs, not at the one cheap listing");
        var shop = new Recipe("shop", RecipeKind.NPC_SHOP, List.of(), List.of(of("NAIL", 1)), 10, Optional.empty(),
                Optional.of("Builder"), Optional.empty());
        row = list(RecipeKind.CRAFTING, false, craft("BAR", 1, of("NAIL", 2)), shop).get("BAR");
        assertEquals(320, row.times(), "640 a day from an NPC");
        try (var spree = game.session().values().publish(NpcStock.SPREE)) {
            spree.set(true);
            row = list(RecipeKind.CRAFTING, false, craft("BAR", 1, of("NAIL", 2)), shop).get("BAR");
            assertTrue(row.times() > 320, "ten times as much with Shopping Spree, got " + row.times());
        }
        prices.cleanBin("CROWN", 9_000_000, 50);
        assertTrue(list(RecipeKind.CRAFTING, false, craft("CROWN", 1, of("NAIL", 2)), shop).isEmpty(), "no sales are known there");
    }

    @Test void fasterJobsOvertakeThoseAlreadyAtTheHalfHourMinimum() {
        trade("ORE", 100, 90, 1_000_000, 1_000_000);
        trade("PLATE", 300_000, 250_000, 1_000_000, 100_000);
        trade("KEY", 80_000, 70_000, 1_000_000, 100_000);
        var recipes = new Recipe[]{forge("PLATE", Duration.ofHours(2), null, of("ORE", 10)),
                forge("KEY", Duration.ofMinutes(20), null, of("ORE", 10))};
        var normal = list(RecipeKind.FORGE, false, recipes);
        assertEquals(List.of("KEY", "PLATE"), List.copyOf(normal.keySet()));
        game.session().values().publish(ForgeTime.QUICK).set(20L);
        var quick = list(RecipeKind.FORGE, false, recipes);
        assertEquals(List.of("PLATE", "KEY"), List.copyOf(quick.keySet()));
        assertEquals(normal.get("KEY").hourly(), quick.get("KEY").hourly());
        assertEquals(normal.get("PLATE").hourly() / 0.7, quick.get("PLATE").hourly(), 0.01);
        game.session().values().publish(ForgeTime.MOLTEN).set(true);
        var both = list(RecipeKind.FORGE, false, recipes);
        assertTrue(both.get("KEY").lore().get(1).endsWith(" in 10m 30s"));
        assertEquals(normal.get("KEY").hourly(), both.get("KEY").hourly());
    }

    @Test void theForgeCountsByTheHourAndWaitsForBuyers() {
        trade("ORE", 100, 90, 1_000_000, 1_000_000);
        trade("PLATE", 300_000, 250_000, 1_000_000, 100_000);
        trade("CUBE", 900_000, 800_000, 1_000_000, 10);
        trade("KEY", 60_000, 50_000, 1_000_000, 100_000);
        var rows = list(RecipeKind.FORGE, false, forge("CUBE", Duration.ofHours(2), null, of("ORE", 10)),
                forge("PLATE", Duration.ofHours(2), "Needs HotM 4", of("ORE", 10)),
                forge("KEY", Duration.ofSeconds(30), null, of("ORE", 10)));
        assertEquals(List.of("PLATE", "KEY", "CUBE"), List.copyOf(rows.keySet()));
        assertEquals((250_000 * 0.9875 - 1000) / 2, rows.get("PLATE").hourly(), 0.01);
        assertEquals((50_000 * 0.9875 - 1000) * 2, rows.get("KEY").hourly(), 0.01, "nobody comes back every 30 seconds");
        assertEquals((800_000 * 0.9875 - 1000) / 24, rows.get("CUBE").hourly(), 0.01, "one a day");
        assertEquals("10 sold a day, about 1 for you", rows.get("CUBE").lore().getLast());
        assertEquals(List.of("Profit 122.9k an hour", "245.9k in 2h", "Costs 1k", "100k sold a day", "Check Heart of the Mountain 4"),
                rows.get("PLATE").lore());
    }

    @Test void whatIsLockedStandsAtTheEndWithItsNeed() {
        trade("ORE", 100, 90, 1_000_000, 1_000_000);
        trade("PLATE", 300_000, 250_000, 1_000_000, 100_000);
        trade("KEY", 60_000, 50_000, 1_000_000, 100_000);
        var rows = new Recipe[]{forge("PLATE", Duration.ofHours(1), "Needs HotM 4", of("ORE", 10)),
                forge("KEY", Duration.ofHours(1), "Needs HotM 3", of("ORE", 10))};
        try (var tier = game.session().values().publish(ValueKey.of("mining.hotm_tier", Long.class))) {
            tier.set(3L);
            var list = list(RecipeKind.FORGE, false, rows);
            assertEquals(List.of("KEY", "PLATE"), List.copyOf(list.keySet()));
            assertTrue(list.get("PLATE").lore().getLast().startsWith("Needs Heart of the Mountain 4"), list.get("PLATE").lore().toString());
            assertEquals("100k sold a day", list.get("KEY").lore().getLast());
            tier.set(4L);
            assertEquals("PLATE", list(RecipeKind.FORGE, false, rows).keySet().iterator().next());
        }
    }

    @Test void npcPricesHaveNoMarket() {
        trade("ORE", 100, 90, 1_000_000, 1_000_000);
        trade("BAR", 3000, 2000, 1_000_000, 100_000);
        prices.valuation(Valuation.NPC);
        assertTrue(list(RecipeKind.CRAFTING, false, craft("BAR", 1, of("ORE", 10))).isEmpty());
    }

    @Test void collectionsAndSlayersOpenRecipes() {
        var tungsten = forge("REFINED_TUNGSTEN", Duration.ofHours(1), "Needs HotM 7", of("ORE", 1));
        assertEquals(List.of("Tungsten III", "Heart of the Mountain 7"),
                CraftNeeds.of(tungsten, PlayerProgress.NONE, OptionalLong.empty()).stream().map(AccessoryNeed::text).toList());
        assertEquals(AccessoryNeed.State.UNKNOWN,
                AccessoryNeed.worst(CraftNeeds.of(tungsten, PlayerProgress.NONE, OptionalLong.empty())));
        var collected = new PlayerProgress(Map.of("tungsten", new PlayerProgress.Collection(3, 0)), Set.of(), Map.of());
        assertEquals(AccessoryNeed.State.MISSING, AccessoryNeed.worst(CraftNeeds.of(tungsten, collected, OptionalLong.of(6))));
        var cloak = craft("ANNIHILATION_CLOAK", 1, of("ORE", 1));
        assertEquals(1, CraftNeeds.of(cloak, PlayerProgress.NONE, OptionalLong.empty()).size());
        assertTrue(CraftNeeds.of(craft("STICK", 1, of("ORE", 1)), PlayerProgress.NONE, OptionalLong.empty()).isEmpty());
    }

    @Test void everyRealRecipeKeepsTheRules() {
        var recipes = new RecipeRegistry(Runnable::run);
        recipes.loadBundled();
        var names = new ArrayList<String>();
        // Every need belongs to a recipe we have, or the line would never be shown.
        for (var recipe : recipes.all()) {
            if (recipe.kind() != RecipeKind.CRAFTING && recipe.kind() != RecipeKind.FORGE) continue;
            if (!CraftNeeds.of(recipe, PlayerProgress.NONE, OptionalLong.empty()).isEmpty()) names.add(recipe.id());
        }
        assertTrue(names.size() > 1200, "only " + names.size());
    }
}
