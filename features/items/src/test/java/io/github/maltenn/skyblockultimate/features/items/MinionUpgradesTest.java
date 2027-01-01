package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.core.item.RecipeRegistry;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;

class MinionUpgradesTest {
    private static final RecipeRegistry RECIPES = new RecipeRegistry(Runnable::run);

    static {
        RECIPES.loadBundled();
    }

    private final FixedPrices prices = new FixedPrices();

    private MinionUpgrades upgrades(Object... sacks) {
        var entries = new ArrayList<SackStock.Entry>();
        for (int i = 0; i < sacks.length; i += 2) {
            entries.add(new SackStock.Entry("x", Optional.of((String) sacks[i]), (Integer) sacks[i + 1], true, 0));
        }
        return new MinionUpgrades(RECIPES, prices, "insta_buy", MinionStock.of(prices, new SackStock(entries), null));
    }

    @Test
    void theTableKnowsEveryMinionTier() {
        assertEquals(69, MinionTable.size());
        var snow = MinionTable.find("Snow Minion").orElseThrow();
        assertEquals(6.5, snow.stats(11).time().orElseThrow());
        assertEquals(960, snow.stats(11).storage().orElseThrow());
        assertEquals("SNOW_BALL", snow.product());
        assertEquals(MinionMenuReading.Stats.EMPTY, snow.stats(13));
        assertTrue(MinionTable.find("Minion").isEmpty());
        for (String name : List.of("Cobblestone Minion", "Cod Minion", "Fishing Minion", "Inferno Minion")) {
            var minion = MinionTable.find(name).orElseThrow();
            for (int tier = 2; tier <= minion.tiers(); tier++) {
                assertTrue(minion.seconds()[tier - 1] <= minion.seconds()[tier - 2], name);
                boolean gone = name.equals("Fishing Minion");
                if (tier < 12) assertEquals(gone, RECIPES.producing(minion.key(tier)).isEmpty(), name + tier);
            }
        }
    }

    /** Items a day at Tier I and XI from docs/game/guides/minions.md. Logs there are with somebody home, 4 and not 3. */
    @Test
    void aDayBringsWhatTheGuideSays() {
        assertEquals(3600 * 0.75, day("Spruce Minion", 1), 1);
        assertEquals(6400 * 0.75, day("Oak Minion", 11), 1);
        assertEquals(2991, day("Slime Minion", 1), 1);
        assertEquals(6480, day("Slime Minion", 11), 1);
        assertEquals(6171, day("Cobblestone Minion", 11), 1);
        assertEquals(1137, day("Tropical Fish Minion", 1), 1);
        // The recipe takes slayer drops, the minion makes something else.
        assertEquals("STRING", MinionTable.find("Tarantula Minion").orElseThrow().product());
        assertEquals("ROTTEN_FLESH", MinionTable.find("Revenant Minion").orElseThrow().product());
        // Nobody we may ask says how much a Sven Minion makes.
        assertEquals("", MinionTable.find("Sven Minion").orElseThrow().product());
        // Three cacti a harvest.
        assertEquals(3 * 1600, day("Cactus Minion", 1), 1);
        assertEquals("IRON_ORE", MinionTable.find("Iron Minion").orElseThrow().product());
    }

    private static double day(String name, int tier) {
        var minion = MinionTable.find(name).orElseThrow();
        return 86_400 / (2 * minion.seconds()[tier - 1]) * minion.harvest();
    }

    /** Since 0.28 it cannot be crafted. Placed ones still work, so its numbers stay. */
    @Test
    void theOldFishingMinionHasNumbersButNoUpgrade() {
        assertEquals(30, MinionTable.find("Fishing Minion").orElseThrow().stats(12).time().orElseThrow());
        assertTrue(RECIPES.producing("FISHING_GENERATOR_1").isEmpty());
    }

    @Test
    void aTierNeverOpenedHasItsPriceAndSacksCount() {
        prices.bazaar("ENCHANTED_COBBLESTONE", 400, 390);
        var bare = upgrades().upgrade("Cobblestone Minion", 9).orElseThrow();
        assertEquals(List.of("ENCHANTED_COBBLESTONE"), bare.parts().stream().map(MinionUpgrades.Part::key).toList());
        long need = bare.parts().getFirst().need();
        assertEquals(400.0 * need, bare.coins().orElseThrow());
        assertFalse(bare.ready());
        var some = upgrades("ENCHANTED_COBBLESTONE", 24).upgrade("Cobblestone Minion", 9).orElseThrow();
        assertEquals(400.0 * (need - 24), some.coins().orElseThrow());
        assertEquals(24, some.parts().getFirst().have());
        assertEquals(Map.of("ENCHANTED_COBBLESTONE", need - 24), some.buy());
        var all = upgrades("ENCHANTED_COBBLESTONE", 5000).upgrade("Cobblestone Minion", 9).orElseThrow();
        assertTrue(all.ready());
        assertEquals(0, all.coins().orElseThrow());
    }

    @Test
    void theNextTierPaysBackWithItsExtraSpeed() {
        prices.bazaar("ENCHANTED_COBBLESTONE", 400, 390);
        var minion = MinionTable.find("Cobblestone Minion").orElseThrow();
        double cost = upgrades().upgrade("Cobblestone Minion", 9).orElseThrow().coins().orElseThrow();
        var next = MinionPayback.of(minion, 8, 1000, OptionalDouble.empty(), upgrades());
        assertEquals(9, next.tier());
        assertEquals(cost, next.cost());
        double gain = 24_000 * (minion.seconds()[7] / minion.seconds()[8] - 1);
        assertEquals(gain, next.perDay(), 1e-9);
        assertEquals(cost / gain, next.days().orElseThrow(), 1e-9);
        var further = MinionPayback.of(minion, 7, 1000, OptionalDouble.empty(), upgrades());
        assertEquals(9, further.tier(), "VIII is no faster than VII");
        assertEquals(cost + upgrades().upgrade("Cobblestone Minion", 8).orElseThrow().coins().orElseThrow(), further.cost());
        assertTrue(next.another().isEmpty(), "no empty slot");
        assertNull(MinionPayback.of(minion, minion.tiers(), 1000, OptionalDouble.of(1000), upgrades()), "the last tier");
        assertNull(MinionPayback.of(minion, 0, 1000, OptionalDouble.of(1000), upgrades()), "tier not read");
        assertNull(MinionPayback.of(minion, 8, 0, OptionalDouble.of(0), upgrades()), "earns nothing");
    }

    @Test
    void anotherMinionCostsAllItsTiersAndNoPriceMeansNoAdvice() {
        prices.bazaar("ENCHANTED_COBBLESTONE", 400, 390).bazaar("COBBLESTONE", 2, 1);
        var minion = MinionTable.find("Cobblestone Minion").orElseThrow();
        var upgrades = upgrades();
        double total = 0;
        for (int tier = 1; tier <= 8; tier++) {
            total += upgrades.upgrade("Cobblestone Minion", tier).orElseThrow().coins().orElse(0);
        }
        assertEquals(total / 12_000, MinionPayback.of(minion, 8, 1000, OptionalDouble.of(500), upgrades).another().orElseThrow(), 1e-9);
        assertNull(MinionPayback.of(MinionTable.find("Snow Minion").orElseThrow(), 8, 1000, OptionalDouble.of(1000), upgrades));
    }

    @Test
    void plainMaterialsInSacksCompactIntoTheRecipe() {
        prices.bazaar("ENCHANTED_COBBLESTONE", 1000, 320).bazaar("COBBLESTONE", 2, 1);
        var held = upgrades("COBBLESTONE", 160 * 10).upgrade("Cobblestone Minion", 9).orElseThrow();
        var bare = upgrades().upgrade("Cobblestone Minion", 9).orElseThrow();
        assertEquals(1600 * 2, bare.coins().orElseThrow() - held.coins().orElseThrow());
        assertEquals("COBBLESTONE", held.buy().keySet().iterator().next());
    }

    /** Enchanted ones sell at once for 5.6 a piece, so nobody finds thousands of raw ones for 2. */
    @Test
    void aHandfulOfCheapRawOnesIsNoPriceForThousands() {
        prices.bazaar("ENCHANTED_COBBLESTONE", 1000, 900).bazaar("COBBLESTONE", 2, 1);
        assertEquals(5.625, upgrades().cost("COBBLESTONE", 1).orElseThrow(), 1e-9);
        var bare = upgrades().upgrade("Cobblestone Minion", 9).orElseThrow();
        assertTrue(bare.coins().orElseThrow() >= 900 * bare.parts().getFirst().need(), bare.toString());
    }

    @Test
    void npcTiersCountTheirFeeAndStones() {
        prices.bazaar("ENCHANTED_COBBLESTONE", 400, 390).bazaar("ENCHANTED_OAK_LOG", 100, 90);
        var bulvar = upgrades().upgrade("Cobblestone Minion", 12).orElseThrow();
        assertEquals(2_000_000 + 1024 * 400, bulvar.coins().orElseThrow());
        assertEquals("Bulvar (NPC)", bulvar.where().orElseThrow());
        var stone = upgrades("ENCHANTED_OAK_LOG", 24).upgrade("Oak Minion", 12).orElseThrow();
        assertEquals(2_000_000 + 1000 * 100, stone.coins().orElseThrow());
        assertTrue(upgrades().upgrade("Slime Minion", 12).isEmpty());
    }

    @Test
    void ironmanRanksByWhatIsHeld() {
        prices.bazaar("REVENANT_FLESH", 100, 90).valuation(Valuation.NPC);
        var u = upgrades("REVENANT_VISCERA", 8).upgrade("Revenant Minion", 6).orElseThrow();
        assertTrue(u.coins().isEmpty());
        assertTrue(u.held() > 0 && u.held() < 1);
    }

    /** Without prices nothing says that Blocks of Diamond are the way to 160 Diamonds: the Diamonds are missing. */
    @Test
    void ironmanNeedsTheMaterialNotItsBlock() {
        prices.valuation(Valuation.NPC);
        var u = upgrades().upgrade("Diamond Minion", 2).orElseThrow();
        assertTrue(u.coins().isEmpty());
        assertEquals(Map.of("DIAMOND", 160L), u.buy());
    }

    /** "Buy" is a word for a profile with a market. Where nothing has a price the card says what is missing. */
    @Test
    void withoutAPriceTheCardSaysNeedsNotBuy() {
        var icon = new CraftedMinions.Icon("Diamond Minion", new java.util.TreeSet<>(List.of(1)),
                new java.util.TreeSet<>(List.of(1, 2)));
        prices.bazaar("DIAMOND", 8, 7);
        var market = upgrades().upgrade("Diamond Minion", 2).orElseThrow();
        assertTrue(market.coins().isPresent());
        var bought = market.buy().entrySet().iterator().next();
        var access = new CraftAccess(io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress.NONE);
        String card = MinionCards.hover(icon, Optional.of(market), 0, id -> id, true, access).toString();
        assertTrue(card.contains(Ui.row("Buy", bought.getKey() + " ×" + bought.getValue()).toString()), card);
        prices.valuation(Valuation.NPC);
        var own = upgrades().upgrade("Diamond Minion", 2).orElseThrow();
        assertTrue(own.coins().isEmpty());
        var missing = own.buy().entrySet().iterator().next();
        card = MinionCards.hover(icon, Optional.of(own), 0, id -> id, true, access).toString();
        assertTrue(card.contains(Ui.row("Needs", missing.getKey() + " ×" + missing.getValue()).toString()), card);
        assertFalse(card.contains(Ui.row("Buy", missing.getKey() + " ×" + missing.getValue()).toString()), card);
    }

    @Test
    void theNextSlotUsesTheCheapestCraftsAndEachItemOnce() {
        prices.bazaar("COBBLESTONE", 1, 1).bazaar("COAL", 10, 9).bazaar("GOLD_INGOT", 50, 40);
        var next = Map.of("Cobblestone Minion", 2, "Coal Minion", 2, "Gold Minion", 2);
        var path = upgrades().path(next, 3);
        assertTrue(path.complete());
        assertEquals(List.of("Cobblestone Minion 2", "Cobblestone Minion 3", "Cobblestone Minion 4"),
                path.steps().stream().map(u -> u.minion() + " " + u.tier()).toList());
        assertEquals(path.steps().stream().mapToDouble(u -> u.coins().orElseThrow()).sum(), path.coins());
        // 160 held pay for tier II only. Tier III needs its own 320.
        var held = upgrades("COBBLESTONE", 160).path(Map.of("Cobblestone Minion", 2), 2);
        assertEquals(List.of(0.0, 320.0), held.steps().stream().map(u -> u.coins().orElseThrow()).toList());
        assertFalse(upgrades().path(Map.of("Snow Minion", 2), 1).complete());
    }

    @Test
    void aWholeAccountIsCheapEnoughForAMenu() {
        for (String id : List.of("COBBLESTONE", "COAL", "IRON_INGOT", "GOLD_INGOT", "DIAMOND", "LAPIS_LAZULI", "WHEAT",
                "CARROT_ITEM", "POTATO_ITEM", "LOG", "LOG:1", "LOG:2", "LOG:3", "LOG_2", "LOG_2:1", "SNOW_BALL")) {
            prices.bazaar(id, 5, 4);
        }
        var names = new HashMap<String, Integer>();
        for (var recipe : RECIPES.all()) {
            String key = recipe.outputs().getFirst().key();
            if (key.endsWith("_GENERATOR_5")) MinionTable.names().stream()
                    .filter(m -> m.key(5).equals(key)).forEach(m -> names.put(m.name(), 5));
        }
        assertTrue(names.size() > 60);
        for (int i = 0; i < 5; i++) upgrades().path(names, 50);
        long start = System.nanoTime();
        for (int i = 0; i < 5; i++) upgrades().path(names, 50);
        double millis = (System.nanoTime() - start) / 5e6;
        assertTrue(millis < 200, "path took " + millis + " ms");
    }
}
