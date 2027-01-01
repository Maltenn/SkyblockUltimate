package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.VisitorStock.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class VisitorStockTest {
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<SackStock> sacks;
    private final List<Map<String, Object>> covered = new ArrayList<>();
    private final List<Map<String, Object>> all = new ArrayList<>();
    private final List<Map<String, Object>> changes = new ArrayList<>();

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var features = module.features().stream().filter(f -> Set.of("garden.visitors", "garden.visitor_stock",
                "garden.visitor_value").contains(f.id().value())).toList();
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new ModuleDescriptor(module.id(), module.dependsOn(), features));
        game.prices().name("HAY", "Enchanted Hay Bale").bazaar("HAY", 10, 6);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("garden");
        values = game.session().values();
        sacks = values.publish(SackStock.STOCK);
        game.services().triggers().listen(Id.of("garden.visitor_covered"), covered::add);
        game.services().triggers().listen(Id.of("garden.visitors_all_covered"), all::add);
        game.services().triggers().listen(Id.of("garden.visitor_stock_changed"), changes::add);
        tab("Sam");
    }

    @AfterEach void safe() {
        assertTrue(game.services().itemGuard().isEmpty());
        assertTrue(game.alerts().stream().allMatch(s -> s.equals("sound PING")), game.alerts().toString());
        assertEquals(List.of(), game.errors());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, island, null));
    }

    private void tab(String name) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of("          Coop (1)", "Me",
                "", "               Info", "Area: Garden", name.isEmpty() ? "Visitors: (0)" : "Visitors: (1)",
                " " + name, " Next Visitor: 5m").stream().map(GameText::of).toList()));
    }

    private void open() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Sam"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(12, "minecraft:clay", null, 1,
                GameText.of("Accept Offer"), List.of("Items Required:", "Enchanted Hay Bale x28", "Rewards:",
                        "+20 Copper").stream().map(GameText::of).toList()))));
    }

    private String panel() {
        var panels = game.services().menuPanels();
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        panels.update(new MenuContents(menu, List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(120, 100);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    private void inventory(int count) {
        var item = new SkyblockItem("HAY", Optional.empty(), "Hay", List.of(), count, Optional.empty(), "",
                false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
        game.kernel().events().post(new InventorySnapshot(Map.of(0, item, 9, item)));
    }

    private void wheat(long count) {
        sacks.set(new SackStock(List.of(new SackStock.Entry("Wheat", Optional.of("WHEAT"), count, true, 0))));
    }

    @Test void craftableTransitionOnlyAfterBaselineOnEachIsland() {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("garden.visitor_craftable"), events::add);
        game.prices().name("ENCHANTED_HAY_BALE", "Enchanted Hay Bale")
                .bazaar("ENCHANTED_HAY_BALE", 30000, 25000).bazaar("WHEAT", 1, 1);
        open();
        wheat(716799);
        assertEquals("WHEAT x1", values.get(RAW).orElseThrow());
        assertEquals(1d, values.get(CRAFT_COST).orElseThrow());
        wheat(716800);
        assertEquals(1L, values.get(CRAFTABLE).orElseThrow());
        assertTrue(values.get(RAW).isEmpty());
        assertEquals(List.of(Map.of("name", "Sam")), events);
        location("hub");
        wheat(1);
        location("garden");
        tab("Sam");
        open();
        wheat(716800);
        wheat(716801);
        assertEquals(1, events.size());
        game.kernel().settings().set(CRAFT, false);
        assertTrue(values.get(CRAFTABLE).isEmpty());
        assertTrue(values.get(CRAFT_COST).isEmpty());
    }

    private void collection(String label) {
        game.menuInTwoParts(2, "Farming Collections", List.of(new SlotItem(10, "minecraft:wheat", "WHEAT", 1,
                GameText.of(label), List.of())));
    }

    @Test void stockReadsItsOwnUnlocksAcrossWarpsAndProfiles() {
        game.kernel().settings().set(Setting.toggle("garden.visitor_value.enabled", true), false);
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("garden.visitor_craftable"), events::add);
        game.prices().name("ENCHANTED_HAY_BALE", "Enchanted Hay Bale")
                .bazaar("ENCHANTED_HAY_BALE", 30000, 25000).bazaar("WHEAT", 1, 1);
        String apple = "00000000-0000-0000-0000-000000000001";
        game.warp("mini1A", "garden", "Apple", apple);
        tab("Sam");
        open();
        wheat(716799);
        assertEquals("WHEAT x1", values.get(RAW).orElseThrow());
        collection("Wheat VIII");
        assertTrue(values.get(RAW).isEmpty());
        assertTrue(values.get(CRAFT_COST).isEmpty());
        wheat(716800);
        assertEquals(0L, values.get(CRAFTABLE).orElseThrow());
        open();
        assertTrue(panel().contains("Needs Wheat XI"), panel());
        assertFalse(panel().contains("You can craft it"));
        assertFalse(values.get(CARD).orElseThrow().toString().contains("Needs"));
        game.warp("mini2B", "hub", "Apple", apple);
        assertEquals(0L, values.get(CRAFTABLE).orElseThrow());
        game.warp("mini3C", "garden", "Pear", "00000000-0000-0000-0000-000000000002");
        tab("Sam");
        open();
        wheat(716801);
        assertEquals(1L, values.get(CRAFTABLE).orElseThrow());
        game.warp("mini4D", "garden", "Apple", apple);
        tab("Sam");
        open();
        wheat(716802);
        assertEquals(0L, values.get(CRAFTABLE).orElseThrow());
        collection("Wheat IX");
        assertTrue(events.isEmpty());
        collection("Wheat XI");
        assertEquals(1L, values.get(CRAFTABLE).orElseThrow());
        collection("Wheat XII");
        assertEquals(List.of(Map.of("name", "Sam")), events);
    }

    @Test void stockAndSettingsFollowLiveInputs() {
        var settings = game.kernel().settings();
        inventory(2);
        assertTrue(values.get(ITEMS).isEmpty());
        open();
        assertTrue(panel().contains("4/28"), panel());
        sacks.set(new SackStock(List.of(new SackStock.Entry("Hay", Optional.of("HAY"), 8, true, 0))));
        assertTrue(panel().contains("12/28"), panel());
        assertEquals("Enchanted Hay Bale x16", values.get(TEXT).orElseThrow());
        assertEquals("Enchanted Hay Bale", values.get(NEXT).orElseThrow());
        assertEquals(Map.of("missing", 1L, "items", 16L, "cost", 160d), changes.getLast());
        settings.set(VisitorValue.PRICE_SOURCE, "order");
        assertEquals(96d, values.get(TOTAL).orElseThrow());
        game.prices().bazaar("HAY", 10, 5);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(80d, values.get(TOTAL).orElseThrow());
        settings.set(ROWS, 1L);
        settings.set(HOURS, 1L);
        settings.set(INVENTORY, false);
        assertEquals(20L, values.get(ITEMS).orElseThrow());
        settings.set(PANEL, false);
        assertFalse(panel().contains("What you have"));
        settings.set(PANEL, true);
        game.accept(new Facts.Chat(GameText.of("You gave some of the required items!"), false));
        assertTrue(panel().contains("Open the offer again"), panel());
        open();
        assertFalse(panel().contains("Open the offer again"));
        game.accept(new Facts.MenuOpened(2, GameText.of("Bazaar"), 54));
        assertFalse(panel().contains("What you have"));
        location("hub");
        open();
        assertFalse(panel().contains("What you have"));
        assertTrue(values.get(Visitors.NAMES).isEmpty());
        assertTrue(values.get(CARD).isPresent());
        settings.set(WHERE, "garden");
        assertTrue(values.get(CARD).isEmpty());
        settings.set(WHERE, "everywhere");
        settings.set(COST, false);
        assertFalse(values.get(CARD).orElseThrow().toString().contains("Total"));
        settings.set(HUD, false);
        assertTrue(values.get(CARD).isEmpty());
        settings.set(SKIP, "sam");
        assertEquals(0L, values.get(ITEMS).orElseThrow());
        settings.set(SKIP, "");
        assertEquals(20L, values.get(ITEMS).orElseThrow());
        location("garden");
        tab("");
        assertTrue(values.get(ITEMS).isEmpty());
        assertEquals(Map.of("missing", 0L, "items", 0L, "cost", -1d), changes.getLast());
    }

    @Test void theListStaysBesideTheBazaar() {
        open();
        game.accept(new Facts.MenuOpened(2, GameText.of("Bazaar ➜ Farming"), 54));
        game.accept(new Facts.MenuContents(2, List.of()));
        assertTrue(panel().contains("Click to search") && panel().contains("Enchanted Hay Bale"), panel());
        game.accept(new Facts.MenuOpened(3, GameText.of("Farming ➜ Wheat"), 54));
        assertFalse(panel().contains("Click to search"));
        game.prices().valuation(io.github.maltenn.skyblockultimate.api.price.Valuation.NPC);
        game.accept(new Facts.MenuOpened(4, GameText.of("Bazaar ➜ Farming"), 54));
        assertFalse(panel().contains("Click to search"), "an Ironman profile cannot buy there");
    }

    @Test void localCoverageOnceThenProfileAndDisableClear() {
        open();
        game.kernel().settings().set(SOUND, true);
        inventory(14);
        inventory(1);
        inventory(14);
        assertEquals(List.of(Map.of("name", "Sam")), covered);
        assertEquals(List.of(Map.of()), all);
        assertEquals(List.of("sound PING"), game.alerts());
        assertEquals("You have everything for your visitors", game.lastLine());
        assertTrue(values.get(CARD).isEmpty());
        game.kernel().events().post(new ProfileChanged(Optional.of("Apple"), "Pear"));
        assertTrue(values.get(TEXT).isEmpty());
        open();
        assertEquals(28L, values.get(ITEMS).orElseThrow());
        game.kernel().settings().set(ALERT, false);
        inventory(14);
        assertEquals(2, covered.size());
        assertEquals(List.of("sound PING"), game.alerts());
        game.kernel().settings().set(Setting.toggle("garden.visitor_stock.enabled", true), false);
        game.kernel().features().refresh();
        for (var key : List.of(MISSING, ITEMS, TOTAL, COVERED, UNREAD, TEXT, NEXT, CARD))
            assertTrue(values.get(key).isEmpty());
    }

    @Test void agingSacksAndOtherProfilesReachAnUnchangedInventory(@TempDir Path folder) {
        long[] now = {3_600_000};
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder.resolve("aging"), () -> Instant.ofEpochMilli(now[0]), module);
        game.prices().name("HAY", "Enchanted Hay Bale").bazaar("HAY", 10, 6);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("garden");
        values = game.session().values();
        sacks = values.publish(SackStock.STOCK);
        tab("Sam");
        open();
        inventory(2);
        sacks.set(new SackStock(List.of(new SackStock.Entry("Hay", Optional.of("HAY"), 8, true, now[0]))));
        assertEquals(16L, values.get(ITEMS).orElseThrow());
        game.kernel().settings().set(HOURS, 1L);
        assertFalse(old());
        now[0] += 3_600_000;
        inventory(2);
        assertFalse(old());
        now[0]++;
        inventory(2);
        assertTrue(old());
        sacks.set(new SackStock(List.of(new SackStock.Entry("Hay", Optional.of("HAY"), 8, true, now[0]))));
        assertFalse(old());
        // Any menu moves it along too.
        now[0] += 3_600_001;
        game.accept(new Facts.MenuOpened(2, GameText.of("Bazaar"), 54));
        assertTrue(old());
        // The inventory was counted before the other profile had an offer.
        game.kernel().events().post(new ProfileChanged(Optional.of("Apple"), "Pear"));
        assertTrue(values.get(ITEMS).isEmpty());
        inventory(3);
        inventory(3);
        open();
        assertEquals(22L, values.get(ITEMS).orElseThrow());
    }

    @Test void aLateItemListReachesAnUnchangedInventory(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder.resolve("late"), () -> Instant.EPOCH, module);
        game.prices().bazaar("HAY", 10, 6);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("garden");
        values = game.session().values();
        tab("Sam");
        open();
        inventory(2);
        assertTrue(values.get(TOTAL).isEmpty());
        // Hypixel's item list arrives without an event.
        game.prices().name("HAY", "Enchanted Hay Bale");
        inventory(2);
        assertEquals(24L, values.get(ITEMS).orElseThrow());
        assertEquals(240d, values.get(TOTAL).orElseThrow());
    }

    private boolean old() {
        return values.get(CARD).orElseThrow().toString().contains("~");
    }

    /** The shopping list keeps only offers whose visitor still waits: another Garden has other visitors. */
    @Test void aVisitToAnotherGardenKeepsYourShoppingList() {
        open();
        assertEquals("Enchanted Hay Bale x28", values.get(TEXT).orElseThrow());
        game.accept(new Facts.MenuClosed(1));
        arrive();
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK GUEST"), List.of()));
        tab("Hans");
        arrive();
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of()));
        tab("Sam");
        assertEquals("Enchanted Hay Bale x28", values.get(TEXT).orElseThrow());
    }

    private void arrive() {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("garden");
    }
}
