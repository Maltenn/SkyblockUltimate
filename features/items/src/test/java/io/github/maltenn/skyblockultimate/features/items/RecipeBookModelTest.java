package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.BazaarBook;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.MagicFind;
import io.github.maltenn.skyblockultimate.api.skyblock.RngMeter;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.core.item.RecipeRegistry;
import io.github.maltenn.skyblockultimate.core.price.CraftGraph;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.nio.file.Path;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class RecipeBookModelTest {
    private final RecipeRegistry recipes = new RecipeRegistry(Runnable::run);
    private final List<Map<String, Object>> viewed = new ArrayList<>();
    private ReplayHarness game;
    private Settings settings;
    private RecipeBookDetails details;
    private ClientMenus.Model menu;

    private static Recipe row(String key, RecipeKind kind, long coins, RecipeStack... inputs) {
        return new Recipe(key + kind, kind, List.of(inputs), List.of(new RecipeStack(key, 1, 0)), coins,
                kind == RecipeKind.FORGE || kind == RecipeKind.KAT_UPGRADE
                        ? Optional.of(Duration.ofHours(6)) : Optional.empty(),
                kind == RecipeKind.NPC_SHOP ? Optional.of("Albert (NPC)") : Optional.empty(), Optional.empty());
    }

    @BeforeEach void setup(@TempDir Path dir) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(RecipeBook.ID)).toList());
        game = ReplayHarness.withServices(dir, () -> Instant.EPOCH, only);
        settings = game.kernel().settings();
        game.kernel().services().register(ClientMenus.class, (owner, opened) -> {
            assertNull(menu);
            menu = opened;
            return Optional.of(() -> {
                menu.closed();
                menu = null;
            });
        });
        game.services().triggers().listen(RecipeBook.VIEWED, viewed::add);
        var rows = new ArrayList<Recipe>();
        rows.add(row("BLADE", RecipeKind.CRAFTING, 0, new RecipeStack("GEM", 2, 0), new RecipeStack("GEM", 1, 8)));
        rows.add(row("BLADE", RecipeKind.FORGE, 0, new RecipeStack("ORE", 3, 1)));
        rows.add(row("GEM", RecipeKind.NPC_SHOP, 200));
        rows.add(row("SAND:1", RecipeKind.NPC_SHOP, 10));
        rows.add(row("FROG;1", RecipeKind.KAT_UPGRADE, 500, new RecipeStack("FROG;0", 1, 0)));
        for (int i = 0; i < 46; i++) rows.add(row("TEST_" + i, RecipeKind.CRAFTING, 0));
        recipes.load(() -> rows);
        var prices = game.prices().bazaar("GEM", 100, 90).bazaar("BLADE", 500, 400);
        details = new RecipeBookDetails(recipes, prices, new CraftGraph(recipes, prices), settings,
                game.session().values(), match -> false);
    }

    @Test void noProfitFromBuyingBackTheOutput() {
        game.prices().lowestBin("WOOL", 1000).cleanBin("WOOL", 1900, 2);
        // Dyeing wool still leaves one wool. The 900 gap is not a crafting profit.
        var same = row("WOOL", RecipeKind.CRAFTING, 0, new RecipeStack("WOOL", 1, 0));
        var fields = details.describe(same, new ArrayList<>());
        assertEquals(1000.0, fields.get("cost"));
        assertFalse(fields.containsKey("profit"));
        var reverse = row("THREAD", RecipeKind.CRAFTING, 0, new RecipeStack("WOOL", 1, 0));
        var forward = row("WOOL", RecipeKind.CRAFTING, 0, new RecipeStack("THREAD", 1, 0));
        var loop = new RecipeRegistry(Runnable::run);
        loop.load(() -> List.of(reverse, forward));
        var book = new RecipeBookDetails(loop, game.prices(), new CraftGraph(loop, game.prices()), settings,
                game.session().values(), match -> false);
        assertFalse(book.describe(forward, new ArrayList<>()).containsKey("profit"));
    }

    private void open(String input) {
        var request = RecipeBookCommand.run(input);
        var index = RecipeBookSearch.index(recipes, game.prices());
        var model = new RecipeBookModel(index, request, index.find(request), details, settings,
                game.services().waypoints(), viewed::add, () -> {}, () -> {}, () -> Instant.EPOCH, () -> {});
        menu = model;
        model.opened();
    }

    private MenuItem slot(int i) {
        return menu.items().stream().filter(s -> s.slot() == i).findFirst().orElseThrow();
    }

    @Test void guidePinsExactRowAndReturnsToItFromSearch() {
        open("blade @craft");
        var choice = CraftChoices.SESSION.of(game.session().values());
        assertNull(choice.current(recipes, 0));
        menu.click(41, 0);
        assertEquals("Unpin recipe", slot(41).name());
        menu.search("test");
        menu.click(50, 0);
        assertEquals("BLADE", slot(0).skyblockId().orElseThrow());
        assertTrue(slot(0).lore().contains("Pinned"));
        menu.click(0, 0);
        assertEquals(recipes.producing("BLADE").getFirst(), choice.current(recipes, 0));
    }

    @Test void gridPriceStockAlternativesAndHistory() {
        open("blade");
        assertEquals(2, slot(10).count());
        assertEquals("GEM", slot(30).skyblockId().orElseThrow());
        assertEquals("Page 1/2", slot(49).name());
        assertEquals(List.of("Cost 300", "Sells for 400", "Profit 95", "Missing: 3 items"), slot(40).lore());
        assertEquals(95.0, viewed.getFirst().get("profit"));
        assertEquals(0, details.missing(Map.of("GEM", 3L), Map.of("GEM", 3L)));
        game.session().values().publish(SackStock.STOCK).set(new SackStock(List.of(
                new SackStock.Entry("Gem", Optional.of("GEM"), 3, true, 0))));
        menu.click(10, 0);
        assertTrue(slot(40).lore().containsAll(List.of("Albert (NPC)", "200 coins")));
        menu.click(51, 0);
        assertTrue(slot(40).lore().contains("Can make now"));
        menu.click(53, 0);
        assertEquals("Page 2/2", slot(49).name());
        assertTrue(slot(40).lore().contains("6h") && slot(40).lore().stream().noneMatch(l -> l.startsWith("Cost")));
        assertFalse(viewed.getLast().containsKey("profit"));
        menu.click(45, 0);
        assertEquals("Craft", slot(40).name());
    }

    /** The Forge's tier is said, and only a tier known to be too low holds "Can make now" back. */
    @Test void aForgeRecipeAboveTheTierCannotBeMadeNow() {
        var plate = new Recipe("plate", RecipeKind.FORGE, List.of(new RecipeStack("GEM", 1, 0)),
                List.of(new RecipeStack("BLADE", 1, 0)), 0, Optional.of(Duration.ofHours(6)), Optional.empty(),
                Optional.of("Needs HotM 7"));
        sacks(1);
        assertEquals(true, details.describe(plate, new ArrayList<>()).get("craftable"), "tier unknown");
        try (var tier = game.session().values().publish(ValueKey.of("mining.hotm_tier", Long.class))) {
            tier.set(6L);
            var lore = new ArrayList<String>();
            assertEquals(false, details.describe(plate, lore).get("craftable"));
            assertTrue(lore.contains("Needs HotM 7") && !lore.contains("Can make now"), lore.toString());
            tier.set(7L);
            lore.clear();
            assertEquals(true, details.describe(plate, lore).get("craftable"));
            assertTrue(lore.contains("Can make now"), lore.toString());
        }
    }

    private void sacks(long gems) {
        game.session().values().publish(SackStock.STOCK).set(new SackStock(List.of(
                new SackStock.Entry("Gem", Optional.of("GEM"), gems, true, 0))));
    }

    private long listed() { return menu.items().stream().filter(i -> i.slot() < 45).count(); }

    @Test void craftableNowCountsCraftsAndProfitAndOpensTheRecipe() {
        open("@now");
        assertEquals("Nothing to craft now", slot(22).name());
        assertEquals(List.of("Open your sacks once to count them"), slot(22).lore());
        sacks(7);
        open("");
        menu.click(46, 0);
        assertEquals("BLADE", slot(0).skyblockId().orElseThrow());
        assertEquals("2× Blade", slot(0).name());
        // Two blades at a 500 offer against six gems sold at 90, both after 1.25% tax.
        assertEquals(List.of("2 crafts", "Profit 454.2"), slot(0).lore());
        assertEquals(1, listed());
        assertEquals("Sort: Profit", slot(46).name());
        menu.click(46, 0);
        assertEquals("Sort: New minions", slot(46).name());
        menu.click(0, 0);
        assertEquals("Recipe details", menu.title());
        assertEquals("viewrecipe BLADE", menu.command(42).orElseThrow().command());
        menu.click(51, 0);
        assertEquals("BLADE", slot(0).skyblockId().orElseThrow());
        assertTrue(menu.command(42).isEmpty());
        menu.search("test");
        assertEquals("Nothing to craft now", slot(22).name());
        menu.click(47, 0);
        assertTrue(listed() > 40);
    }

    @Test void craftableNowUsesNpcPricesAndGoesAlone() {
        sacks(3);
        game.prices().valuation(Valuation.NPC).npc("BLADE", 5).npc("GEM", 4);
        open("@now blade");
        assertEquals(List.of("1 craft", "Loses 7, NPC prices"), slot(0).lore());
        assertEquals("Use @now without another filter, like /sbu recipe @now minion", RecipeBookCommand.run("@now uses:gem").error());
        assertEquals("Use @now without another filter, like /sbu recipe @now minion", RecipeBookCommand.run("@forge @now").error());
        assertTrue(RecipeBook.suggestions(recipes, game.prices(), "@now bla").contains("@now Blade"));
    }

    private void trade(String key, double offer, double order) {
        game.prices().bazaar(key, offer, order).bazaarBook(key, new BazaarBook(List.of(new BazaarBook.Level(order, 1_000_000, 9)),
                List.of(new BazaarBook.Level(offer, 1_000_000, 9)), 7_000_000, 7_000_000, Instant.EPOCH));
    }

    @Test void craftsThatPaySwitchBetweenForgeAndOrders() {
        game.prices().bazaarUpdated(Instant.EPOCH);
        open("@profit");
        assertEquals("Nothing pays now", slot(22).name());
        trade("GEM", 100, 90);
        trade("ORE", 10, 9);
        trade("BLADE", 50_000, 40_000);
        open("@profit");
        assertEquals("BLADE", slot(0).skyblockId().orElseThrow());
        assertEquals(1, listed());
        assertEquals("At the crafting table", slot(48).name());
        assertEquals("Buy and sell at once", slot(46).name());
        menu.click(46, 0);
        assertEquals("order", settings.get(RecipeBook.PRICE));
        assertEquals("Buy orders, sell offers", slot(46).name());
        assertTrue(slot(0).lore().getFirst().startsWith("Profit up to "), slot(0).lore().toString());
        menu.click(48, 0);
        assertEquals("In the Forge", slot(48).name());
        assertTrue(slot(0).lore().getFirst().endsWith(" an hour"), slot(0).lore().toString());
        menu.click(0, 0);
        assertEquals("Forge", slot(40).name());
        // The page counts as the list did: one's own offer, after tax.
        assertTrue(slot(40).lore().contains("Sells for 50k"), slot(40).lore().toString());
        var level = game.session().values().publish(ForgeTime.QUICK);
        level.set(20L);
        menu.click(51, 0);
        assertTrue(slot(0).lore().get(1).endsWith(" in 4h 12m"));
        menu.click(0, 0);
        assertTrue(slot(40).lore().contains("4h 12m · normally 6h"));
        game.session().values().publish(ForgeTime.MOLTEN).set(true);
        menu.click(51, 0);
        assertTrue(slot(0).lore().get(1).endsWith(" in 3h 9m"));
        assertEquals("In the Forge", slot(48).name());
        menu.search("nothing like it");
        assertEquals("Nothing pays now", slot(22).name());
        game.prices().bazaarUpdated(Instant.EPOCH.minusSeconds(7200));
        open("@profit");
        assertEquals("Bazaar prices 2h old", slot(22).name(), "a margin of two hours ago is none");
        game.prices().bazaarUpdated(Instant.EPOCH);
        open("@profit");
        menu.click(50, 0);
        assertEquals("Crafts that pay", slot(50).name());
        game.prices().valuation(Valuation.NPC);
        open("@profit");
        assertEquals("No market on this profile", slot(22).name());
        assertTrue(RecipeBook.suggestions(recipes, game.prices(), "@profit bla").contains("@profit Blade"));
        assertTrue(RecipeBook.suggestions(recipes, game.prices(), "@profit @forge bla").contains("@profit @forge Blade"));
    }

    @Test void progressFollowsTheOpenListAndItsPartsAcrossProfiles() {
        game.warp("mini1", "hub", "Apple", CraftUnlockTest.APPLE);
        var more = new RecipeRegistry(Runnable::run);
        var gem = new RecipeStack("GEM", 1, 0);
        more.load(() -> List.of(row("COAL_GENERATOR_1", RecipeKind.CRAFTING, 0, gem),
                row("SVEN_GENERATOR_1", RecipeKind.CRAFTING, 0, gem),
                row("BLADE", RecipeKind.CRAFTING, 0, new RecipeStack("COAL_GENERATOR_1", 1, 0))));
        details = new RecipeBookDetails(more, game.prices(), details.costs(), settings, game.session().values(),
                match -> false, game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class));
        sacks(1);
        var request = RecipeBookCommand.run("@now");
        var index = RecipeBookSearch.index(more, game.prices());
        menu = new RecipeBookModel(index, request, index.find(request), details, settings,
                game.services().waypoints(), viewed::add, () -> {}, () -> {}, () -> Instant.EPOCH, () -> {});
        assertEquals(2, listed());
        CraftUnlockTest.mining(game);
        menu.tick();
        assertEquals(1, listed());
        assertTrue(RecipeBookNow.list(List.of("BLADE"), details, RecipeBookNow.Sort.NAME, RecipeBookNow.Reach.PARTS).isEmpty());
        CraftUnlockTest.page(game, "COAL_GENERATOR_1", false);
        assertTrue(RecipeBookNow.list(List.of("BLADE"), details, RecipeBookNow.Sort.NAME, RecipeBookNow.Reach.PARTS).containsKey("BLADE"));
        CraftUnlockTest.page(game, "COAL_GENERATOR_1", true);
        CraftUnlockTest.wolf(game, 3);
        menu.tick();
        assertEquals("Nothing to craft now", slot(22).name());
        CraftUnlockTest.page(game, "OTHER", false);
        CraftUnlockTest.wolf(game, 4);
        CraftUnlockTest.mining(game, "Coal I");
        menu.tick();
        assertEquals(2, listed());
        assertTrue(RecipeBookNow.list(List.of("BLADE"), details, RecipeBookNow.Sort.NAME, RecipeBookNow.Reach.PARTS).containsKey("BLADE"));
        game.warp("mini2", "hub", "Pear", CraftUnlockTest.OTHER);
        CraftUnlockTest.mining(game, "Coal");
        menu.tick();
        assertEquals(1, listed());
        game.warp("mini3", "hub", "Apple", CraftUnlockTest.APPLE);
        menu.tick();
        assertEquals(2, listed());
    }

    @Test void aNewMinionTierGoesFirstAndALockedRecipeIsLeftOut() {
        var trackers = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        for (String line : List.of("You are playing on profile: Apple", "Profile ID: 00000000-0000-0000-0000-000000000001"))
            game.accept(new Facts.Chat(io.github.maltenn.skyblockultimate.domain.fact.GameText.of(line), false));
        var more = new RecipeRegistry(Runnable::run);
        var gem = new RecipeStack("GEM", 1, 0);
        more.load(() -> List.of(row("BLADE", RecipeKind.CRAFTING, 0, gem), row("SECRET", RecipeKind.CRAFTING, 0, gem),
                row("ACACIA_GENERATOR_1", RecipeKind.CRAFTING, 0, gem), row("ACACIA_GENERATOR_2", RecipeKind.CRAFTING, 0, gem)));
        details = new RecipeBookDetails(more, game.prices(), details.costs(), settings, game.session().values(),
                match -> false, trackers);
        game.accept(new Facts.MenuOpened(3, io.github.maltenn.skyblockultimate.domain.fact.GameText.of("Foraging Collections"), 54));
        game.accept(new Facts.MenuContents(3, List.of(new io.github.maltenn.skyblockultimate.domain.fact.SlotItem(
                49, "minecraft:barrier", null, 1, io.github.maltenn.skyblockultimate.domain.fact.GameText.of("Back"), List.of()))));
        var minions = new MinionBook(trackers.tracker(Id.of("items.minion_helper")));
        minions.merge(new CraftedMinions.Page(1, 1, Map.of(10, new CraftedMinions.Icon("Acacia Minion",
                new TreeSet<>(Set.of(1)), new TreeSet<>(Set.of(1, 2, 3))))));
        var plans = new CraftPlanBook();
        plans.save(new CraftPlanBook.Saved(new CraftPlanBook.Recipe(new CraftPlanBook.Item("Secret", Optional.of("SECRET")),
                1, List.of(new CraftPlanBook.Material(new CraftPlanBook.Item("Gem", Optional.of("GEM")), 1, false)), true),
                1, Map.of()));
        var saved = trackers.tracker(Id.of("items.supercraft_presets"));
        plans.encode().forEach(saved::setLabel);
        sacks(1);
        var keys = List.of("ACACIA_GENERATOR_1", "ACACIA_GENERATOR_2", "BLADE", "SECRET");
        assertEquals(List.of("BLADE", "ACACIA_GENERATOR_1", "ACACIA_GENERATOR_2"),
                List.copyOf(RecipeBookNow.list(keys, details, RecipeBookNow.Sort.PROFIT).keySet()));
        var rows = RecipeBookNow.list(keys, details, RecipeBookNow.Sort.MINIONS);
        assertEquals("ACACIA_GENERATOR_2", rows.keySet().iterator().next());
        assertEquals(List.of("New minion tier", "1 craft", "No price"), rows.get("ACACIA_GENERATOR_2").lore());
        assertFalse(rows.get("ACACIA_GENERATOR_1").newMinion());
    }

    @Test void pagingFilterUsesAndZeroRows() {
        open("test");
        assertEquals("Page 1/2", slot(49).name());
        menu.click(53, 0);
        assertEquals("Page 2/2", slot(49).name());
        menu.click(0, 0);
        assertEquals(List.of("Can make now"), slot(40).lore());
        menu.click(51, 0);
        assertEquals("Page 2/2", slot(49).name());
        menu.click(47, 0);
        assertEquals("Kind: Craft", slot(47).name());
        open("uses:gem");
        assertEquals("Blade", slot(25).name());
        menu.click(25, 0);
        assertEquals("Page 1/2", slot(49).name());
    }

    private int find(String name) {
        return menu.items().stream().filter(s -> s.name().contains(name)).findFirst().orElseThrow().slot();
    }

    @Test void aDropShowsItsMobsAndAMobItsDrops() {
        game.prices().name("SUMMONING_EYE", "Summoning Eye").bazaar("SUMMONING_EYE", 1000, 800)
                .name("ENDER_PEARL", "Ender Pearl").bazaar("ENDER_PEARL", 10, 5);
        open("enchanted ender pearl");
        // No recipe in this catalogue, so the item opens on where it comes from.
        assertEquals("Sources", menu.title());
        int zealot = menu.items().stream().filter(s -> s.name().equals("Zealot")).findFirst().orElseThrow().slot();
        assertTrue(slot(zealot).lore().containsAll(List.of("2.5%", "About 1 in 40", "The End")), slot(zealot).lore().toString());
        menu.click(zealot, 0);
        assertEquals("Mob drops", menu.title());
        assertTrue(slot(find("Ender Pearl")).lore().contains("~20 coins per kill"), slot(find("Ender Pearl")).lore().toString());
        assertEquals("Zealot", slot(48).name());
        assertEquals("minecraft:enderman_spawn_egg", slot(48).itemId(), "the mob it looks like");
        menu.click(51, 0);
        assertEquals("Sources", menu.title());
        assertTrue(viewed.isEmpty());
    }

    @Test void theSameMeterAsTheCollectionLog() {
        game.prices().name("SCYTHE_BLADE", "Scythe Blade");
        settings.set(MagicFind.YOURS, 150.0);
        try (var live = game.session().values().publish(RngMeter.current("zombie"))) {
            live.set(new RngMeter("Scythe Blade", "", 6200, 10000, 280, 1));
            open("revenant horror v");
            assertEquals("RNG meter 62%, full in about 14 bosses like your last", slot(find("Scythe Blade")).lore().getLast());
        }
    }

    @Test void theChancesOfAMobWithThePlayersMagicFind() {
        game.prices().name("SORROW", "Sorrow").bazaar("SORROW", 1_000_000, 1_000_000).name("SCYTHE_BLADE", "Scythe Blade");
        details = new RecipeBookDetails(recipes, game.prices(), details.costs(), settings, game.session().values(), match -> false,
                game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class));
        open("ghost");
        assertTrue(slot(48).lore().contains("Open your stats once for your own chances"), slot(48).lore().toString());
        assertEquals(List.of("0.4%", "About 1 in 250", "~4k coins per kill"), slot(find("Sorrow")).lore());
        settings.set(MagicFind.YOURS, 150.0);
        // The feature is on, so what is typed in is what counts.
        assertEquals(150, game.session().values().get(MagicFind.TOTAL).orElseThrow());
        open("ghost");
        assertTrue(slot(48).lore().contains("With your 150 Magic Find"), slot(48).lore().toString());
        assertEquals(List.of("About 1 in 100 with your 150 Magic Find", "Base 0.4%, 1 in 250", "50% after 69 kills, 90% after 230",
                "+25 Magic Find saves about 9 kills", "~10k coins per kill"), slot(find("Sorrow")).lore());
        open("revenant horror v");
        assertEquals("The RNG meter is not counted", slot(find("Scythe Blade")).lore().getLast());
        assertTrue(slot(48).lore().contains("Needs Zombie Slayer 7"), slot(48).lore().toString());
        open("revenant horror iv");
        assertEquals("Some drops need a Slayer level", slot(48).lore().getLast());
        open("ashfang");
        assertTrue(menu.items().stream().anyMatch(i -> i.lore().contains("Magic Find does not help here")));
        settings.set(io.github.maltenn.skyblockultimate.api.skyblock.DropOdds.SHOWN, false);
        open("ghost");
        assertEquals(List.of("0.4%", "About 1 in 250", "~4k coins per kill"), slot(find("Sorrow")).lore());
    }

    @Test void theTimeAtThePlayersOwnPace() {
        var trackers = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class);
        assertEquals(0, io.github.maltenn.skyblockultimate.api.skyblock.DropOdds.pace(trackers, "Ghost"));
        for (int i = 0; i < 9; i++) trackers.tracker(Id.of("mob_kills")).add("ghost", 1);
        assertEquals(0, io.github.maltenn.skyblockultimate.api.skyblock.DropOdds.pace(trackers, "Ghost"), "too few");
    }

    @Test void mobsAreFoundByNameAndHaveTheirOwnFilter() {
        open("zealot bruiser");
        assertEquals("Mob drops", menu.title());
        open("@drop zealo");
        assertEquals("Kind: Drop", slot(47).name());
        assertTrue(menu.items().size() > 5);
        menu.click(47, 0);
        assertEquals("Kind: All", slot(47).name());
        open("@drop anvil");
        assertEquals("Trade", slot(0).lore().getFirst());
        assertTrue(RecipeBookCommand.run("@drop uses:gem").error().contains("without another filter"));
        assertTrue(RecipeBook.suggestions(recipes, game.prices(), "zealot b").contains("Zealot Bruiser"));
        assertTrue(RecipeBook.suggestions(recipes, game.prices(), "@drop zealot b").contains("@drop Zealot Bruiser"));
        assertFalse(RecipeBook.suggestions(recipes, game.prices(), "@craft zealot").contains("Zealot"));
    }

    @Test void theSearchBoxStartsOver() {
        open("blade");
        assertEquals("Recipe details", menu.title());
        assertEquals("blade", menu.searchText().orElseThrow());
        long version = menu.version();
        menu.search("test_4");
        assertTrue(menu.version() > version);
        assertEquals("Recipe book", menu.title());
        menu.search("test_45 ");
        assertEquals("TEST_45", slot(0).skyblockId().orElseThrow());
        assertEquals("test_45 ", menu.searchText().orElseThrow());
        menu.click(51, 0);
        assertEquals("Recipe details", menu.title());
        assertEquals("GEM", slot(30).skyblockId().orElseThrow());
        menu.search("no such thing at all");
        assertEquals("No matches", slot(22).name());
    }

    @Test void anNpcCanBeMarked() {
        open("gem");
        var npc = ItemSources.bundled().npc("Albert (NPC)").orElseThrow();
        assertEquals("Mark Albert", slot(48).name());
        menu.click(48, 0);
        var saved = game.services().waypoints().savedOn(npc.island()).getFirst();
        assertEquals(List.of("Albert", npc.x(), npc.y(), npc.z()), List.of(saved.name(), saved.x(), saved.y(), saved.z()));
        assertEquals("Unmark Albert", slot(48).name());
        menu.click(48, 0);
        assertTrue(game.services().waypoints().savedOn(npc.island()).isEmpty());
    }

    @Test void variantIdDoesNotBecomeAQuantity() {
        open("SAND:1");
        menu.click(47, 0);
        assertEquals(List.of(new ShoppingListBook.Goal("SAND:1", 1)),
                ShoppingListBook.resolve(settings.get(ShoppingList.ITEMS), game.prices(), recipes).goals());
    }

    @Test void forgeTimeUnderCole() {
        open("BLADE");
        menu.click(53, 0);
        assertTrue(slot(40).lore().contains("6h"));
        assertFalse(slot(40).lore().toString().contains("normally"));
        menu.click(45, 0);
        game.session().values().publish(ValueKey.of("mayor.perk.molten_forge.active", Boolean.class)).set(true);
        menu.click(53, 0);
        assertTrue(slot(40).lore().contains("4h 30m (Cole) · normally 6h"), slot(40).lore().toString());
        open("FROG;1");
        assertFalse(slot(40).lore().toString().contains("Cole"), "Kat is not the Forge");
    }

    @Test void katAndListRoundTrip() {
        settings.set(ShoppingList.ITEMS, "GEM:2");
        open("FROG;1");
        assertTrue(slot(40).lore().containsAll(List.of("500 coins", "6h")));
        menu.click(47, 0);
        assertEquals(List.of(new ShoppingListBook.Goal("GEM", 2), new ShoppingListBook.Goal("FROG;1", 1)),
                ShoppingListBook.resolve(settings.get(ShoppingList.ITEMS), game.prices(), recipes).goals());
        settings.set(Setting.toggle("items.shopping_list.enabled", true), false);
        open("gem");
        assertTrue(menu.items().stream().noneMatch(s -> s.slot() == 47));
    }

    @Test void combinesInventoryAndSacks() {
        var held = new SkyblockItem("GEM", Optional.empty(), "Gem", List.of(), 2, Optional.empty(), "",
                false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
        game.session().values().publish(SackStock.STOCK).set(new SackStock(List.of(
                new SackStock.Entry("Gem", Optional.of("GEM"), 1, true, 0))));
        details = new RecipeBookDetails(recipes, game.prices(), details.costs(), settings,
                game.session().values(), match -> match.test(held));
        open("blade");
        assertEquals(true, viewed.getFirst().get("craftable"));
        assertTrue(slot(40).lore().contains("Can make now"));
    }

    @Test void profileAndOrder() {
        settings.set(RecipeBook.PRICE, "order");
        open("blade");
        assertTrue(slot(40).lore().contains("Cost 270.3"));
        game.prices().valuation(Valuation.NPC).npc("GEM", 5).npc("BLADE", 15);
        open("blade");
        assertTrue(slot(40).lore().containsAll(List.of("NPC prices", "Cost 15", "Sells for 15")));
        assertFalse(slot(40).lore().contains("Profit 0"));
    }

    @Test void onlyActiveOnSkyblockAndReleasesHandle() {
        var enabled = Setting.toggle("items.recipe_book.enabled", true);
        Runnable fire = () -> game.services().triggers().fire(RecipeBook.OPEN, Map.of("query", "hyperion"));
        fire.run();
        assertNull(menu);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        settings.set(enabled, false);
        game.kernel().features().refresh();
        fire.run();
        assertNull(menu);
        settings.set(enabled, true);
        game.kernel().features().refresh();
        fire.run();
        fire.run();
        assertEquals("Hyperion", slot(25).name());
        assertEquals(1, viewed.size());
        menu.click(52, 0);
        assertNull(menu);
        fire.run();
        assertNotNull(menu);
        settings.set(enabled, false);
        game.kernel().features().refresh();
        assertNull(menu);
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test void missingPartsAreCraftedFirstWhenAsked() {
        var more = new RecipeRegistry(Runnable::run);
        more.load(() -> List.of(
                row("BLADE", RecipeKind.CRAFTING, 0, new RecipeStack("GEM_BLOCK", 2, 0), new RecipeStack("GEM", 1, 0)),
                row("GEM_BLOCK", RecipeKind.CRAFTING, 0, new RecipeStack("GEM", 9, 0)),
                row("GEM", RecipeKind.CRAFTING, 0, new RecipeStack("GEM_BLOCK", 1, 0))));
        details = new RecipeBookDetails(more, game.prices(), details.costs(), settings, game.session().values(),
                match -> false);
        var sacks = game.session().values().publish(SackStock.STOCK);
        sacks.set(new SackStock(List.of(new SackStock.Entry("Gem", Optional.of("GEM"), 59, true, 0))));
        var keys = List.of("BLADE");
        assertTrue(RecipeBookNow.list(keys, details, RecipeBookNow.Sort.PROFIT).isEmpty());
        var row = RecipeBookNow.list(keys, details, RecipeBookNow.Sort.PROFIT, RecipeBookNow.Reach.PARTS).get("BLADE");
        assertEquals(3, row.times(), "19 gems each");
        assertEquals("First 6\u00D7 " + ShoppingListBook.name(game.prices(), "GEM_BLOCK"), row.lore().getLast());
        sacks.set(new SackStock(List.of(new SackStock.Entry("Gem", Optional.of("GEM"), 18, true, 0))));
        assertTrue(RecipeBookNow.list(keys, details, RecipeBookNow.Sort.PROFIT, RecipeBookNow.Reach.PARTS).isEmpty(), "the last gem is missing");
    }

    @Test void theForgeCountsOnlyWhenAskedAndSaysHowLong() {
        var more = new RecipeRegistry(Runnable::run);
        var bar = new Recipe("bar", RecipeKind.FORGE, List.of(new RecipeStack("GEM", 4, 0)),
                List.of(new RecipeStack("BAR", 1, 0)), 0, Optional.of(java.time.Duration.ofHours(8)), Optional.empty(),
                Optional.of("Heart of the Mountain 2"));
        more.load(() -> List.of(bar, row("BLADE", RecipeKind.CRAFTING, 0, new RecipeStack("BAR", 2, 0))));
        details = new RecipeBookDetails(more, game.prices(), details.costs(), settings, game.session().values(),
                match -> false);
        sacks(9);
        var keys = List.of("BLADE", "BAR");
        assertTrue(RecipeBookNow.list(keys, details, RecipeBookNow.Sort.PROFIT, RecipeBookNow.Reach.PARTS).isEmpty());
        var rows = RecipeBookNow.list(keys, details, RecipeBookNow.Sort.PROFIT, RecipeBookNow.Reach.FORGE);
        assertEquals("First forge 2\u00D7 " + ShoppingListBook.name(game.prices(), "BAR") + " \u00B7 8h each",
                rows.get("BLADE").lore().getLast());
        assertTrue(rows.get("BAR").lore().containsAll(List.of("2 in the Forge", "8h each", "Heart of the Mountain 2")),
                rows.get("BAR").lore().toString());
        game.session().values().publish(ForgeTime.QUICK).set(20L);
        rows = RecipeBookNow.list(keys, details, RecipeBookNow.Sort.PROFIT, RecipeBookNow.Reach.FORGE);
        assertTrue(rows.get("BAR").lore().contains("5h 36m each"));
        assertTrue(rows.get("BLADE").lore().getLast().endsWith(" · 5h 36m each"));
    }

    @Test void theButtonGoesFromReadyToPartsToForge() {
        open("@now");
        assertEquals("Only what is ready", slot(48).name());
        menu.click(48, 0);
        assertEquals("With parts to craft first", slot(48).name());
        menu.click(48, 0);
        assertEquals("With the Forge too", slot(48).name());
        menu.click(48, 0);
        assertEquals("Only what is ready", slot(48).name());
    }

    @Test void backToAListMadeWithAnotherReach() {
        var more = new RecipeRegistry(Runnable::run);
        more.load(() -> List.of(row("BAR", RecipeKind.FORGE, 0, new RecipeStack("GEM", 4, 0)),
                row("BLADE", RecipeKind.CRAFTING, 0, new RecipeStack("BAR", 2, 0))));
        details = new RecipeBookDetails(more, game.prices(), details.costs(), settings, game.session().values(),
                match -> false);
        sacks(9);
        var request = RecipeBookCommand.run("@now");
        var index = RecipeBookSearch.index(more, game.prices());
        menu = new RecipeBookModel(index, request, index.find(request), details, settings,
                game.services().waypoints(), viewed::add, () -> {}, () -> {}, () -> Instant.EPOCH, () -> {});
        menu.click(48, 0);
        menu.click(48, 0);
        assertEquals(2, listed());
        menu.click(0, 0);
        menu.search("");
        menu.click(46, 0);
        menu.click(48, 0);
        assertEquals("Only what is ready", slot(48).name());
        menu.click(51, 0);
        menu.click(51, 0);
        assertEquals("Recipe details", menu.title());
        menu.click(51, 0);
        assertEquals("Only what is ready", slot(48).name());
        assertEquals("Nothing to craft now", slot(22).name());
    }
}
