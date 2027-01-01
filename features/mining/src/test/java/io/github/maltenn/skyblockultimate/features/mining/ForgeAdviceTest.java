package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.RecipeStack;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.BazaarBook;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ForgeAdviceTest {
    private static final String ID = "00000000-0000-0000-0000-000000000001";
    private static final OptionalLong UNKNOWN = OptionalLong.empty();
    private final FixedPrices prices = new FixedPrices();

    private static Recipe job(String out, long hours, long coins, String need, String input, long count) {
        return new Recipe(out, RecipeKind.FORGE, List.of(new RecipeStack(input, count, 0)),
                List.of(new RecipeStack(out, 1, 0)), coins, Optional.of(Duration.ofHours(hours)), Optional.empty(),
                Optional.ofNullable(need));
    }

    private void product(String id, double sell, long week) {
        prices.bazaar(id, sell * 1.2, sell).bazaarBook(id, new BazaarBook(List.of(), List.of(), week, 10, Instant.EPOCH));
    }

    private ForgeAdvice advise(OptionalLong tier, double speed, Recipe... recipes) {
        return ForgeAdvice.of(List.of(recipes), prices, 0.9, tier, speed);
    }

    @Test
    void sortsByTheHourAndNamesTheBestSingleRun() {
        prices.bazaar("ORE", 100, 50).name("QUICK", "Quick Bar");
        product("QUICK", 2_000, 9_000);
        product("SLOW_PLATE", 10_000, 9_000);
        var advice = advise(UNKNOWN, 1, job("SLOW_PLATE", 10, 500, null, "ORE", 10), job("QUICK", 1, 0, null, "ORE", 10));
        assertEquals(List.of(new ForgeAdvice.Job("Quick Bar", 800, 3600, 0), new ForgeAdvice.Job("Slow Plate", 7_500, 36_000, 0)),
                advice.best());
        assertEquals("Slow Plate", advice.longRun().name());
        // Half the time is twice the hourly figure.
        assertEquals(1_600, advise(UNKNOWN, 0.5, job("QUICK", 1, 0, null, "ORE", 10)).best().getFirst().hourly(), 0.01);
    }

    @Test
    void leavesOutWhatIsUnknownThinTooShortOrALoss() {
        prices.bazaar("ORE", 100, 50).lowestBin("CRYSTAL", 5);
        product("BAR", 2_000, 9_000);
        assertEquals(ForgeAdvice.NONE, advise(UNKNOWN, 1, job("BAR", 1, 0, null, "CRYSTAL", 1)));
        assertEquals(ForgeAdvice.NONE, advise(UNKNOWN, 1, job("BAR", 1, 0, null, "ORE", 18)));
        assertEquals(ForgeAdvice.NONE, advise(UNKNOWN, 1, job("BAR", 0, 0, null, "ORE", 1)));
        prices.lowestBin("DRILL", 1e9);
        assertEquals(ForgeAdvice.NONE, advise(UNKNOWN, 1, job("DRILL", 1, 0, null, "ORE", 1)));
        product("RARE", 1e6, ForgeAdvice.WEEKLY - 1);
        prices.bazaar("NO_BOOK", 2e6, 1e6);
        var advice = advise(UNKNOWN, 1, job("RARE", 1, 0, null, "ORE", 1), job("NO_BOOK", 1, 0, null, "ORE", 1),
                job("BAR", 1, 0, null, "ORE", 1));
        assertEquals(List.of("Bar"), advice.best().stream().map(ForgeAdvice.Job::name).toList());
        assertEquals("Bar", advice.longRun().name());
    }

    @Test
    void npcPricesNeverMixWithTheMarket() {
        prices.valuation(Valuation.NPC).bazaar("ORE", 1, 1).npc("BAR", 1_000);
        product("MARKET", 1e6, 9_000);
        assertEquals(ForgeAdvice.NONE, advise(UNKNOWN, 1, job("BAR", 1, 0, null, "ORE", 1)));
        prices.npc("ORE", 10);
        var advice = advise(UNKNOWN, 1, job("BAR", 1, 100, null, "ORE", 10), job("MARKET", 1, 0, null, "ORE", 1));
        assertEquals(List.of(new ForgeAdvice.Job("Bar", 800, 3600, 0)), advice.best());
    }

    @Test
    void theTierCountsOnceItIsKnown() {
        prices.bazaar("ORE", 100, 50);
        product("HIGH", 5_000, 9_000);
        product("LOW", 1_000, 9_000);
        Recipe high = job("HIGH", 1, 0, "HotM 7", "ORE", 1);
        Recipe low = job("LOW", 1, 0, "HotM 2", "ORE", 1);
        assertEquals(List.of(7L, 2L), advise(UNKNOWN, 1, high, low).best().stream().map(ForgeAdvice.Job::need).toList());
        assertEquals(List.of("Low"), advise(OptionalLong.of(6), 1, high, low).best().stream().map(ForgeAdvice.Job::name).toList());
        assertEquals(0, advise(OptionalLong.of(7), 1, high, low).best().getFirst().need());
    }

    @Test
    void readsATierHoweverItIsWritten() {
        for (String text : List.of("HotM 5", "HOTM_5", "HotM V", "Heart of the Mountain Tier 5", "Requires Heart of the Mountain V!",
                "hotm: 5", "HotM5")) {
            assertEquals(5, ForgeAdvice.tier(text), text);
        }
        assertEquals(4, ForgeAdvice.tier("HotM IV"));
        assertEquals(9, ForgeAdvice.tier("HotM IX"));
        assertEquals(10, ForgeAdvice.tier("HotM 10"));
        assertEquals(0, ForgeAdvice.tier("Tungsten Collection VI"));
    }

    @Test
    void speedupsMultiply() {
        assertEquals(1, Forge.speed(null, false), 1e-9);
        assertEquals(0.75, Forge.speed(null, true), 1e-9);
        assertEquals(0.895, Forge.speed(perk(1, HotmPerk.State.ENABLED), false), 1e-9);
        assertEquals(0.805, Forge.speed(perk(19, HotmPerk.State.ENABLED), false), 1e-9);
        assertEquals(0.525, Forge.speed(perk(20, HotmPerk.State.ENABLED), true), 1e-9);
        assertEquals(1, Forge.speed(perk(20, HotmPerk.State.DISABLED), false), 1e-9);
    }

    private static HotmPerk perk(int level, HotmPerk.State state) {
        return new HotmPerk("Quick Forge", level, 20, state, false, null);
    }

    /** The bundled recipes through the real wiring. */
    @Test
    void theCardNamesTheNextJobOnlyWhileASlotIsOpen(@TempDir Path folder) throws InterruptedException {
        var game = ReplayHarness.withServices(folder, () -> Instant.parse("2026-12-14T12:00:00Z"),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        Values values = game.kernel().services().get(Values.class);
        for (int i = 0; i < 2000 && game.kernel().services().get(Recipes.class).size() == 0; i++) {
            game.ticks(1);
            Thread.sleep(5);
        }
        Recipe titanium = game.kernel().services().get(Recipes.class).producing("REFINED_TITANIUM").stream()
                .filter(r -> r.kind() == RecipeKind.FORGE).findFirst().orElseThrow();
        titanium.inputs().forEach(input -> game.prices().bazaar(input.key(), 1, 1));
        game.prices().bazaar("REFINED_TITANIUM", 2e6, 1_200_000).name("REFINED_TITANIUM", "Refined Titanium")
                .bazaarBook("REFINED_TITANIUM", new BazaarBook(List.of(), List.of(), 20_000, 10, Instant.EPOCH));
        game.warp("mini1A", MiningTab.DWARVEN_MINES, "Apple", ID);
        tab(game, "1) Refined Diamond: 5m", "2) LOCKED");
        assertTrue(values.get(Forge.BEST).isEmpty(), "a locked slot is not free");
        tab(game, "1) Refined Diamond: 5m", "2) EMPTY");
        assertEquals(Optional.of("Refined Titanium"), values.get(Forge.BEST));
        String card = MiningTest.plain(Forge.content(values));
        assertTrue(card.contains("Next: Refined Titanium"), card);
        assertFalse(card.contains("Best per run"), card);
        // The empty slot is remembered where the tab list does not show the Forge.
        game.warp("mini2B", "hub", "Apple", ID);
        assertEquals(Optional.of("Refined Titanium"), values.get(Forge.BEST));
        values.publish(HudWidget.EXPANDED).set(true);
        assertTrue(MiningTest.plain(Forge.content(values)).contains("Best per run: Refined Titanium"));
        game.kernel().settings().set(Forge.ADVICE, false);
        assertTrue(values.get(Forge.BEST).isEmpty());
        game.kernel().settings().set(Forge.ADVICE, true);
        assertEquals(Optional.of("Refined Titanium"), values.get(Forge.BEST));
        // Without an NPC price it is unknown, not the market's.
        game.prices().valuation(Valuation.NPC);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
        assertTrue(values.get(Forge.BEST).isEmpty());
        game.prices().valuation(Valuation.MARKET);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
        game.warp("mini3C", MiningTab.DWARVEN_MINES, "Apple", ID);
        tab(game, "1) Refined Diamond: 5m", "2) Refined Diamond: 8h");
        assertTrue(values.get(Forge.BEST).isEmpty());
        assertEquals(List.of(), game.errors());
    }

    /**
     * Mithril: 100k in 6 hours. Titanium: 170k in 12. By the clock Mithril is ahead (16.7k/h against 14.2k/h), but a player
     * who looks in twice a day leaves each job lying for about 6 hours: 8.3k/h against 9.4k/h.
     */
    @Test
    void aShortJobWaitsForThePlayer(@TempDir Path folder) throws InterruptedException {
        var now = new Instant[] {Instant.parse("2026-12-14T12:00:00Z")};
        var game = ReplayHarness.withServices(folder, () -> now[0], new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        Values values = game.kernel().services().get(Values.class);
        for (int i = 0; i < 2000 && game.kernel().services().get(Recipes.class).size() == 0; i++) {
            game.ticks(1);
            Thread.sleep(5);
        }
        game.prices().bazaar("ENCHANTED_MITHRIL", 1, 1).bazaar("ENCHANTED_TITANIUM", 1, 1);
        for (var product : java.util.Map.of("REFINED_MITHRIL", 101_300, "REFINED_TITANIUM", 172_200).entrySet()) {
            game.prices().bazaar(product.getKey(), 2e6, product.getValue()).bazaarBook(product.getKey(),
                    new BazaarBook(List.of(), List.of(), 20_000, 10, Instant.EPOCH));
        }
        game.warp("mini1A", MiningTab.DWARVEN_MINES, "Apple", ID);
        tab(game, "1) EMPTY");
        assertEquals(Optional.of("Refined Titanium"), values.get(Forge.BEST));
        values.publish(HudWidget.EXPANDED).set(true);
        assertTrue(MiningTest.plain(Forge.content(values)).contains("Taken out after: about 6h"), MiningTest.plain(Forge.content(values)));
        // Somebody who stands beside the Forge takes each job out within minutes.
        for (int i = 0; i < 3; i++) {
            tab(game, "1) Refined Umber: 1h");
            now[0] = now[0].plusSeconds(3600);
            tab(game, "1) Refined Umber: Ready!");
            now[0] = now[0].plusSeconds(300);
            tab(game, "1) EMPTY");
        }
        assertEquals(Optional.of("Refined Mithril"), values.get(Forge.BEST));
        assertTrue(MiningTest.plain(Forge.content(values)).contains("Taken out after: about 5m"), MiningTest.plain(Forge.content(values)));
        // The habit is remembered, and a warp in between changes nothing.
        game.warp("mini2B", "hub", "Apple", ID);
        assertEquals(Optional.of("Refined Mithril"), values.get(Forge.BEST));
        // Jobs that end while the player is away: from the end of the job, not from the late alert.
        for (int i = 0; i < 4; i++) {
            game.warp("mini3C", MiningTab.DWARVEN_MINES, "Apple", ID);
            tab(game, "1) Refined Umber: 1h");
            game.warp("mini4D", "hub", "Apple", ID);
            now[0] = now[0].plusSeconds(10 * 3600);
            game.warp("mini3C", MiningTab.DWARVEN_MINES, "Apple", ID);
            tab(game, "1) Refined Umber: Ready!");
            tab(game, "1) EMPTY");
        }
        assertEquals(Optional.of("Refined Titanium"), values.get(Forge.BEST));
        assertEquals(List.of(), game.errors());
    }

    private ForgeAdvice withProgress(PlayerProgress progress, Recipe... recipes) {
        return ForgeAdvice.of(List.of(recipes), prices, new SaleFees(true, 0.1, 0), OptionalLong.of(7),
                1, 0, List.of(), progress);
    }

    @Test
    void bothRankingsSkipLockedJobsBeforeChoosingTheLeaders() {
        prices.bazaar("ORE", 1, 1);
        var plate = job("TUNGSTEN_PLATE", 3, 0, "Needs HotM 7", "ORE", 1);
        var key = job("UMBER_KEY", 1, 0, null, "ORE", 1);
        var husk = job("FRIGID_HUSK", 1, 0, null, "ORE", 1);
        var bar = job("BAR", 1, 0, null, "ORE", 1);
        product("TUNGSTEN_PLATE", 10_000, 9000);
        product("UMBER_KEY", 5000, 9000);
        product("FRIGID_HUSK", 4000, 9000);
        product("BAR", 100, 9000);
        var low = new PlayerProgress(Map.of("Tungsten", new PlayerProgress.Collection(5, 49_999)), Set.of("Mining"), Map.of());
        assertEquals(ForgeAdvice.NONE, withProgress(low, plate, key, husk));
        var advice = withProgress(low, plate, key, husk, bar);
        assertEquals(List.of("Bar"), names(advice));
        assertEquals(advice.best().getFirst(), advice.longRun());
        assertEquals("", advice.longRun().collection());
        var unread = withProgress(PlayerProgress.NONE, plate).longRun();
        assertEquals("Tungsten VI", unread.collection());
        assertEquals(0, unread.need());
        for (var reached : List.of(new PlayerProgress.Collection(6, 49_999), new PlayerProgress.Collection(7, 100_000),
                new PlayerProgress.Collection(5, 50_000))) {
            var progress = new PlayerProgress(Map.of("Tungsten", reached), Set.of(), Map.of());
            var allowed = withProgress(progress, plate, bar);
            assertEquals(List.of("Tungsten Plate", "Bar"), names(allowed));
            assertEquals("", allowed.longRun().collection());
        }
    }

    @Test
    void miningAloneFollowsTheOpenSlotAcrossCollectionReadsAndProfiles(@TempDir Path folder) throws InterruptedException {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        Values values = game.kernel().services().get(Values.class);
        for (int i = 0; i < 2000 && game.kernel().services().get(Recipes.class).size() == 0; i++) {
            game.ticks(1);
            Thread.sleep(5);
        }
        game.prices().bazaar("GLACITE_AMALGAMATION", 1, 1).bazaar("REFINED_TUNGSTEN", 1, 1)
                .bazaar("TUNGSTEN_PLATE", 2e6, 1e6)
                .bazaarBook("TUNGSTEN_PLATE", new BazaarBook(List.of(), List.of(), 9000, 10, Instant.EPOCH));
        game.warp("mini1A", MiningTab.DWARVEN_MINES, "Apple", ID);
        tab(game, "1) EMPTY");
        values.publish(HudWidget.EXPANDED).set(true);
        String card = MiningTest.plain(Forge.content(values));
        assertTrue(card.contains("Next: Tungsten Plate"), card);
        assertEquals(2, card.split("HotM 7, Tungsten VI", -1).length - 1, card);
        game.accept(new Facts.MenuOpened(1, GameText.of("Mining Collections"), 54));
        game.accept(new Facts.MenuContents(1, List.of(tungsten("Tungsten V"))));
        assertTrue(values.get(Forge.JOBS).isEmpty());
        assertTrue(values.get(Forge.BEST).isEmpty());
        assertTrue(values.get(Forge.BEST_HOUR).isEmpty());
        assertEquals(5, values.get(PlayerProgress.VALUE).orElseThrow().collections().get("Tungsten").tier());
        game.accept(new Facts.MenuClosed(1));
        game.accept(new Facts.MenuOpened(2, GameText.of("Mining Collections"), 54));
        game.accept(new Facts.MenuContents(2, List.of(tungsten("Tungsten VI"))));
        assertEquals(List.of(), game.errors());
        assertEquals(6, values.get(PlayerProgress.VALUE).orElseThrow().collections().get("Tungsten").tier());
        game.accept(new Facts.MenuClosed(2));
        assertEquals(Optional.of("Tungsten Plate"), values.get(Forge.BEST));
        var jobs = values.get(Forge.JOBS).orElseThrow();
        assertEquals(jobs.best().getFirst().hourly(jobs.idle()), values.get(Forge.BEST_HOUR).orElseThrow());
        game.warp("mini2B", "hub", "Apple", ID);
        assertEquals(Optional.of("Tungsten Plate"), values.get(Forge.BEST));
        assertFalse(MiningTest.plain(Forge.content(values)).contains("Tungsten VI"));
        game.warp("mini3C", MiningTab.DWARVEN_MINES, "Pear", "00000000-0000-0000-0000-000000000002");
        assertTrue(values.get(Forge.JOBS).isEmpty());
        assertTrue(values.get(Forge.BEST).isEmpty());
        assertTrue(values.get(Forge.BEST_HOUR).isEmpty());
        tab(game, "1) EMPTY");
        assertTrue(MiningTest.plain(Forge.content(values)).contains("HotM 7, Tungsten VI"));
        assertEquals(List.of(), game.errors());
    }

    private static SlotItem tungsten(String name) {
        return new SlotItem(11, "minecraft:stone", "TUNGSTEN", 1, GameText.of(name), List.of());
    }

    private static void tab(ReplayHarness game, String... rows) {
        var all = new ArrayList<>(List.of("               Info", "Area: Dwarven Mines", "Forges:"));
        for (String row : rows) all.add(" " + row);
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, all.stream().map(GameText::of).toList()));
        game.ticks(20);
    }

    private ForgeAdvice market(String... running) {
        return ForgeAdvice.of(List.of(job("GEMSTONE_CHAMBER", 4, 0, null, "ORE", 1), job("FORGE_TRAVEL_SCROLL", 5, 0, null, "ORE", 1),
                job("WILL_O_WISP", 1, 0, null, "ORE", 1), job("BAR", 1, 0, null, "ORE", 1)), prices,
                new SaleFees(true, 0.1, 0.01), UNKNOWN, 1, 0, List.of(running));
    }

    private static List<String> names(ForgeAdvice advice) {
        return advice.best().stream().map(ForgeAdvice.Job::name).toList();
    }

    @Test
    void auctionsCountOnlyWhereTheyWereSeenSelling() {
        prices.bazaar("ORE", 100_000, 50).name("GEMSTONE_CHAMBER", "Gemstone Chamber").name("FORGE_TRAVEL_SCROLL", "Forge Scroll");
        product("BAR", 120_000, 9_000);
        for (String id : List.of("GEMSTONE_CHAMBER", "FORGE_TRAVEL_SCROLL", "WILL_O_WISP")) {
            prices.lowestBin(id, 900_000).averageBin(id, 800_000, 700_000);
        }
        // Worth the lowest of the three prices, after the fee for listing it.
        var advice = market();
        assertEquals(List.of("Gemstone Chamber", "Forge Scroll", "Bar"), names(advice));
        assertEquals(AuctionFees.afterBin(700_000, 0.01) - 100_000, advice.best().getFirst().profit(), 0.01);
        assertTrue(advice.best().getFirst().auction());
        assertFalse(advice.best().getLast().auction());
        // The market takes one scroll at a time.
        assertEquals(List.of("Gemstone Chamber", "Bar"), names(market("Forge Scroll", "Gemstone Chamber")));
        // One offer without a past is no price.
        prices.averageBin("GEMSTONE_CHAMBER", 800_000, 0);
        assertEquals(List.of("Forge Scroll", "Bar"), names(market()));
        // Nobody on Ironman sells at the Auction House.
        prices.valuation(Valuation.NPC);
        assertEquals(List.of(), names(market()));
    }
}
