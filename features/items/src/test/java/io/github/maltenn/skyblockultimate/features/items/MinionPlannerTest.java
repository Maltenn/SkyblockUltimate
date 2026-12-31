package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.BazaarBook;
import io.github.maltenn.skyblockultimate.api.price.BazaarTax;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage.Row;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@code /sbu minions} with a market of a few products, where every number can be worked out by hand. */
class MinionPlannerTest {
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";
    private static final String COBBLESTONE = "coins:COBBLESTONE_GENERATOR";

    @TempDir Path folder;
    private ReplayHarness game;
    private RankedPage page;

    @BeforeEach
    void start() {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().value().equals("items.minion_planner")).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, only);
        game.services().installRankedPages(opened -> {
            page = opened;
            return true;
        });
        game.warp("mini1", "hub", "Apple", PROFILE);
        game.kernel().settings().set(BazaarTax.SETTING, 0L);
        // Raw ones are worth their share of the enchanted item: 480 / 160 = 3 coins sold, 640 / 160 = 4 bought.
        game.prices().bazaar("ENCHANTED_COBBLESTONE", 640, 480).bazaar("COBBLESTONE", 4, 1).npc("COBBLESTONE", 1)
                .npc("ENCHANTED_COBBLESTONE", 160);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private String run(String input) {
        var reply = game.services().modCommands().run(input);
        assertTrue(reply.done(), reply.text());
        return reply.text();
    }

    private Row row(int tab, String id) {
        return page.rows(tab).stream().filter(row -> row.id().equals(id)).findFirst()
                .orElseThrow(() -> new AssertionError(page.rows(tab).toString()));
    }

    @Test
    void saysWhenPricesAreOld() {
        run("minions");
        assertTrue(page.summary().isEmpty());
        game.prices().bazaarUpdated(Instant.EPOCH.minusSeconds(5 * 3600));
        assertTrue(page.summary().toString().contains("Bazaar prices 5h old"), page.summary().toString());
    }

    private void setup(String fuel, String upgrades) {
        game.kernel().settings().set(MinionPlanner.FUEL, fuel);
        game.kernel().settings().set(MinionPlanner.UPGRADES, upgrades);
    }

    private List<String> details(String id) { return AccessoryPages.text(page.details(id)); }

    private void turn(String label) {
        page.actions(MinionPage.SETUP).stream().filter(action -> action.label().equals(label)).findFirst().orElseThrow()
                .local().orElseThrow().run();
        page.version();
    }

    /** 768 cobblestone fit at Tier IX, once a day, at 3 coins. The 192 more of X and XI never pay for their tiers. */
    @Test
    void aMinionWithoutUpgradesIsItsStorageADay() {
        setup("none", "none");
        run("minions");
        var row = row(MinionPage.COINS, COBBLESTONE);
        assertEquals("+2.3k/day", row.gain());
        assertEquals("Cobblestone I", details(COBBLESTONE).stream().filter(line -> line.startsWith("Cobblestone I ")).findFirst()
                .orElseThrow().replaceAll(" : .*", ""));
        assertEquals(RankedPage.State.UNKNOWN, row.state(), "collections were never opened");
        assertTrue(row.note().startsWith("full in "), row.note());
    }

    /**
     * Compactor and lava at XI: 7 s / 1.25 = 5.6 s, 7,714.29 cobblestone a day, all of which fits. 7,714.29 x 3 = 23,143.
     */
    @Test
    void theBestSetupFitsTheBudget() {
        setup("lava", "compactor");
        game.prices().bazaar("SUPER_COMPACTOR_3000", 200_000, 150_000).bazaar("ENCHANTED_LAVA_BUCKET", 160_000, 60_000);
        run("minions 100m");
        var row = row(MinionPage.COINS, COBBLESTONE);
        assertEquals("Cobblestone Minion XI", row.name());
        assertEquals("Lava + Compactor", row.note());
        assertEquals("+23.1k/day", row.gain());
        assertEquals("Best first", row.group());
        assertTrue(details(COBBLESTONE).contains("48× Enchanted Cobblestone : 23k"), details(COBBLESTONE).toString());
        assertTrue(details(COBBLESTONE).contains("Every 12h : 23.1k"), details(COBBLESTONE).toString());
        // 160 x 48.2 a day at 160 coins of an NPC, of which the hopper gives 70%.
        assertTrue(details(COBBLESTONE).contains("Never, with a hopper : 5.4k"), details(COBBLESTONE).toString());

        // 200k and 160k for both are beyond this one.
        run("minions 250k");
        assertTrue(page.facts().contains("up to 250k each"), page.facts());
        assertEquals("Save up for", row(MinionPage.COINS, COBBLESTONE).group());
        // Left to itself it crafts what is cheaper, stays within the budget and never does worse than that with more.
        setup("auto", "auto");
        assertEquals("Best first", row(MinionPage.COINS, COBBLESTONE).group());
        run("minions 100m");
        assertEquals("Lava + Compactor + Expander", row(MinionPage.COINS, COBBLESTONE).note());
    }

    @Test
    void theTaxComesOffAndAnNpcTakesNone() {
        setup("lava", "compactor");
        game.prices().bazaar("SUPER_COMPACTOR_3000", 200_000, 150_000).bazaar("ENCHANTED_LAVA_BUCKET", 160_000, 60_000);
        game.kernel().settings().set(BazaarTax.SETTING, 200L);
        run("minions 100m");
        assertEquals("+22.7k/day", row(MinionPage.COINS, COBBLESTONE).gain());
        assertTrue(page.facts().endsWith("after tax"), page.facts());
        long before = page.version();
        game.prices().valuation(Valuation.NPC);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.NPC));
        assertNotEquals(before, page.version());
        assertTrue(page.facts().endsWith("NPC prices"), page.facts());
        // Lava has no recipe price here. The player chose it, so the minions stay, without a cost.
        assertEquals("No price", row(MinionPage.COINS, COBBLESTONE).group());
        assertTrue(row(MinionPage.COINS, COBBLESTONE).gain().matches("\\+[\\d.]+k?/day"));
        assertEquals("", row(MinionPage.COINS, "coins:SNOW_GENERATOR").price().replaceAll("No price", ""));
    }

    @Test
    void emptyingLessOftenCostsWhatDoesNotFit() {
        setup("none", "none");
        run("minions 3d");
        assertTrue(page.facts().startsWith("emptied every 3 days"), page.facts());
        // Now a storage has to last three days, and the 576 of Tier VII are what is worth its price: 576 x 3 / 3.
        assertEquals("+576/day", row(MinionPage.COINS, COBBLESTONE).gain());
        turn("How often");
        assertTrue(page.facts().startsWith("emptied every 7 days"), page.facts());
        turn("Upgrades");
        turn("Fuel");
        assertTrue(details(MinionPage.SETUP).containsAll(List.of("Fuel : Lava", "Upgrades : Compactor")), details(MinionPage.SETUP).toString());
        var wrong = game.services().modCommands().run("minions often");
        assertFalse(wrong.done());
        assertTrue(wrong.text().contains("/sbu minions 3d"), wrong.text());
    }

    /** 25 minions make 192,857 cobblestone a day. 700,000 sold a week are 100,000 a day. */
    @Test
    void aFullSetThatFloodsTheMarketSellsSlowly() {
        setup("lava", "compactor");
        game.prices().bazaar("SUPER_COMPACTOR_3000", 200_000, 150_000).bazaar("ENCHANTED_LAVA_BUCKET", 160_000, 60_000)
                .bazaarBook("COBBLESTONE", new BazaarBook(List.of(), List.of(), 700_000, 0, Instant.EPOCH));
        run("minions 100m");
        assertTrue(row(MinionPage.COINS, COBBLESTONE).note().contains("sells slowly"));
        assertTrue(details(COBBLESTONE).contains("Of what the Bazaar takes : 193%"), details(COBBLESTONE).toString());
    }

    @Test
    void aLockedRecipeIsUnlockedFirst() {
        try (var progress = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.value.Values.class).publish(PlayerProgress.VALUE)) {
            progress.set(new PlayerProgress(Map.of("Cobblestone", new PlayerProgress.Collection(0, 20)), Set.of("Mining"), Map.of()));
            run("minions");
            var row = row(MinionPage.COINS, COBBLESTONE);
            assertEquals("Unlock first", row.group());
            assertEquals("Cobblestone I · 20 of 50", row.note());
            assertEquals(RankedPage.State.MISSING, row.state());
            // Somebody else's finished one needs no recipe.
            game.prices().lowestBin("COBBLESTONE_GENERATOR_5", 9_000);
            game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
            row = row(MinionPage.COINS, COBBLESTONE);
            assertEquals("Best first", row.group());
            assertEquals("Cobblestone Minion V", row.name());
            assertTrue(details(COBBLESTONE).stream().anyMatch(line -> line.contains("does not count as a unique craft")));
        }
    }

    /** One listing for a coin and one for a billion, beside the 9,000 and 40,000 these tiers usually cost. */
    @Test
    void oneAbsurdListingChangesNothing() {
        try (var progress = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.value.Values.class).publish(PlayerProgress.VALUE)) {
            progress.set(new PlayerProgress(Map.of("Cobblestone", new PlayerProgress.Collection(0, 20)), Set.of("Mining"), Map.of()));
            setup("none", "none");
            game.prices().lowestBin("COBBLESTONE_GENERATOR_5", 9_000).averageBin("COBBLESTONE_GENERATOR_5", 9_000, 9_000)
                    .lowestBin("COBBLESTONE_GENERATOR_9", 40_000).averageBin("COBBLESTONE_GENERATOR_9", 40_000, 40_000);
            run("minions 1m");
            var coins = row(MinionPage.COINS, COBBLESTONE);
            var payback = row(MinionPage.PAYBACK, "payback:COBBLESTONE_GENERATOR");
            var cost = details(COBBLESTONE);
            for (double[] now : new double[][] {{1, 40_000}, {9_000, 1}, {1e9, 40_000}, {9_000, 1e9}}) {
                game.prices().lowestBin("COBBLESTONE_GENERATOR_5", now[0]).lowestBin("COBBLESTONE_GENERATOR_9", now[1]);
                game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
                page.version();
                assertEquals(coins, row(MinionPage.COINS, COBBLESTONE));
                assertEquals(payback, row(MinionPage.PAYBACK, "payback:COBBLESTONE_GENERATOR"));
                assertEquals(cost, details(COBBLESTONE));
            }
        }
    }

    @Test
    void aMinionWithoutASourceIsNotRanked() {
        run("minions");
        var rows = page.rows(MinionPage.COINS).stream().filter(row -> row.group().equals("Drops not known")).map(Row::name).toList();
        assertEquals(List.of("Copper Minion", "Sven Minion"), rows);
        assertEquals("", row(MinionPage.COINS, "unknown:SVEN_GENERATOR").gain());
        assertTrue(details("unknown:SVEN_GENERATOR").contains("Makes : Not known"), details("unknown:SVEN_GENERATOR").toString());
        assertEquals(List.of("Wiki"), page.actions("unknown:SVEN_GENERATOR").stream().map(RankedPage.Action::label).toList());
    }

    /**
     * An NPC sells logs at 5 coins: 64 are a Small Storage for 320, and eight enchanted ones more a Medium one for 6,720.
     * Tier IV with its 9 slots keeps 384 + 576 cobblestone a week, 960 x 3 / 7 = 411.4 a day.
     */
    @Test
    void aStorageChestIsSuggestedWhenItPays() {
        setup("none", "auto");
        // A Super Compactor would make a week fit, for 138k.
        run("minions 7d 20k");
        var row = row(MinionPage.COINS, COBBLESTONE);
        assertTrue(row.note().startsWith("Medium Storage · full in "), row.note());
        assertEquals("+411.4/day", row.gain());
        assertTrue(details(COBBLESTONE).contains("Medium Storage : 6.7k"), details(COBBLESTONE).toString());
        // Every tier is shown with the chest: 64 + 576 cobblestone a week at Tier I.
        assertTrue(details(COBBLESTONE).stream().anyMatch(line -> line.startsWith("I : 274.3 ")), details(COBBLESTONE).toString());
        // The Medium one is beyond this budget.
        run("minions 5k");
        assertTrue(row(MinionPage.COINS, COBBLESTONE).note().startsWith("Small Storage"), row(MinionPage.COINS, COBBLESTONE).note());
        // A player who wants no upgrades hears of none.
        setup("none", "none");
        assertFalse(row(MinionPage.COINS, COBBLESTONE).note().contains("Storage"));
        // With a compactor a day fits, so no chest is worth its price.
        setup("lava", "auto");
        run("minions 1d 100m");
        assertFalse(row(MinionPage.COINS, COBBLESTONE).note().contains("Storage"), row(MinionPage.COINS, COBBLESTONE).note());
    }

    @Test
    void theChestAMinionHasIsCounted() {
        setup("none", "none");
        run("minions 7d");
        // Every coin of Tier I by hand: 64 cobblestone a week.
        assertTrue(details(COBBLESTONE).stream().anyMatch(line -> line.startsWith("I : 27.4 ")), details(COBBLESTONE).toString());
        place(new PlacedMinion.Beside(2, 9, 1), 1);
        // One never looked into says nothing.
        place(PlacedMinion.Beside.CLOSED, 5);
        page.version();
        assertTrue(details(COBBLESTONE).stream().anyMatch(line -> line.startsWith("I : 274.3 ")), details(COBBLESTONE).toString());
        assertTrue(details(COBBLESTONE).contains("Your Medium Storage : counted"), details(COBBLESTONE).toString());
        assertFalse(row(MinionPage.COINS, COBBLESTONE).note().contains("Storage"), "nothing to buy");
        // With another one that has no chest, that is true for only some of them.
        place(PlacedMinion.Beside.NOTHING, 9);
        page.version();
        assertTrue(details(COBBLESTONE).stream().anyMatch(line -> line.startsWith("I : 27.4 ")), details(COBBLESTONE).toString());
    }

    private void place(PlacedMinion.Beside chest, int x) {
        var tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("items.minion_storage"));
        var line = new PlacedMinion(new io.github.maltenn.skyblockultimate.api.world.Vec3(x, 100, 1), "Cobblestone Minion", 1, true,
                1, 0, 0, chest, PlacedMinion.NONE, 0).encode();
        tracker.setLabel("placed", tracker.label("placed").map(old -> old + "\n" + line).orElse(line));
    }

    @Test
    void theInfernoMinionIsNamedForWhoCanUseIt() {
        run("minions");
        assertFalse(page.rows(MinionPage.COINS).stream().anyMatch(row -> row.name().equals("Inferno Minion")), "not for a new player");
        try (var progress = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.value.Values.class).publish(PlayerProgress.VALUE)) {
            progress.set(new PlayerProgress(Map.of(), Set.of(), Map.of("Blaze", 2)));
            page.version();
            assertFalse(page.rows(MinionPage.COINS).stream().anyMatch(row -> row.name().equals("Inferno Minion")));
            progress.set(new PlayerProgress(Map.of(), Set.of(), Map.of("Blaze", 3)));
            page.version();
            var row = row(MinionPage.COINS, "unknown:INFERNO_GENERATOR");
            assertEquals("Not ranked", row.group());
            assertEquals("Fuel decides: see its menu", row.note());
            assertEquals("", row.gain());
            assertTrue(details("unknown:INFERNO_GENERATOR").stream().anyMatch(line -> line.contains("Open one on your island")),
                    details("unknown:INFERNO_GENERATOR").toString());
        }
    }

    @Test
    void theFirstSnowMinionIsNoCraft() {
        game.prices().bazaar("ENCHANTED_SNOW_BLOCK", 2_000, 1_600).bazaar("SNOW_BLOCK", 12, 8).bazaar("SNOW_BALL", 3, 2);
        run("minions");
        assertTrue(row(MinionPage.COINS, "coins:SNOW_GENERATOR").price().endsWith(" + Tier I"));
        assertTrue(details("coins:SNOW_GENERATOR").stream().anyMatch(line -> line.startsWith("Tier I is no craft")));
    }

    @Test
    void theNextSlotListsTheCheapestCrafts() {
        run("minions");
        assertTrue(page.rows(MinionPage.SLOT).isEmpty());
        assertEquals("Open /craftedminions once", page.nothing(MinionPage.SLOT));
        // As the Crafted Minions menu left it, read by another feature.
        var tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("items.minion_helper"));
        new MinionBook(tracker).merge(new CraftedMinions.Page(1, 1, Map.of(10, new CraftedMinions.Icon("Cobblestone Minion",
                new java.util.TreeSet<>(Set.of(1, 2, 3)), new java.util.TreeSet<>(Set.of(1, 2, 3, 4, 5, 6))))));
        run("minions");
        var rows = page.rows(MinionPage.SLOT);
        assertEquals("Next minion slot", rows.getFirst().name());
        assertEquals("2 crafts", rows.getFirst().gain());
        assertEquals(List.of("Cobblestone Minion IV", "Cobblestone Minion V"), rows.stream().skip(1).map(Row::name).toList());
        assertFalse(details(rows.get(1).id()).isEmpty());
        assertTrue(details(MinionPage.NEXT).stream().anyMatch(line -> line.contains("Still to craft : 2")), details(MinionPage.NEXT).toString());
    }

    @Test
    void theSkillTabCountsXpOfWhatFits() {
        setup("none", "none");
        run("minions");
        // 768 cobblestone at 0.1.
        var row = row(MinionPage.XP, "xp:COBBLESTONE_GENERATOR");
        assertEquals("Mining", row.group());
        assertEquals("+76.8 XP/day", row.gain());
    }

    /** The page stays open over a warp, and nothing of it needs the island. */
    @Test
    void aWarpChangesNothing() {
        run("minions 5m");
        var before = page.rows(MinionPage.COINS).toString();
        game.warp("mini2", "dynamic", "Apple", PROFILE);
        page.version();
        assertEquals(before, page.rows(MinionPage.COINS).toString());
    }
}
