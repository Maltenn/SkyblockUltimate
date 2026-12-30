package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class AuctionCompareTest {
    @TempDir Path folder;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Settings settings;
    private Menu menu;
    private List<SkyblockItem> items;
    private int container;
    private final List<Map<String, Object>> deals = new ArrayList<>(), warnings = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().services().get(Settings.class);
        game.prices().lowestBin("A", 1000).averageBin("A", 900, 1000);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().equals("items.ah_deal")) deals.add(fields);
            if (id.value().equals("items.ah_overpriced")) warnings.add(fields);
        });
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private static SkyblockItem item(String name, String... lore) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"A\"}"), name, List.of(lore), 1).orElseThrow();
    }

    private static SlotItem button(String name, String lore) {
        return new SlotItem(31, "paper", null, 1, GameText.of(name), List.of(GameText.of(lore)));
    }

    private Size open(String title, SlotItem button, SkyblockItem... listings) {
        game.accept(new Facts.MenuOpened(++container, GameText.of(title), 54));
        items = List.of(listings);
        var slots = new ArrayList<SlotItem>();
        for (var item : items) {
            slots.add(new SlotItem(17 + slots.size(), "paper", item.id(), item.count(), GameText.of(item.name()),
                    item.lore().stream().map(GameText::of).toList()));
        }
        if (button != null) slots.add(button);
        game.accept(new Facts.MenuContents(container, slots));
        menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        // A renderer can query menu slots before drawing the panel on the first frame.
        for (var slot : menu.items()) assertTrue(mark(slot.slot()).isEmpty());
        return draw();
    }

    private Size draw() {
        return game.services().menuPanels().update(new MenuContents(Optional.of(menu), items),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
    }

    private void redraw() {
        for (int i = 0; i < 20; i++) game.services().menuPanels().tick();
        draw();
    }

    private Optional<SlotDecoration> mark(int slot) {
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu);
    }

    private <T> Optional<T> value(String key, Class<T> type) {
        return game.session().values().get(ValueKey.of("items.ah_compare_" + key, type));
    }

    private List<String> lines() {
        return game.services().tooltips().lines(items.getFirst()).stream().map(TooltipLine::text).toList();
    }

    @Test
    void browserSearchAndSettings() {
        for (String title : List.of("Auctions Browser", "Auctions: \"test")) {
            assertTrue(open(title, null, item("Low", "Buy it now: 800 coins"), item("Mid", "Buy it now: 1,000 coins"),
                    item("High", "Buy it now: 1,300 coins")).width() > 0);
            assertEquals("auctions_browser", menu.type()); // search titles too (domain audit 2026-12-21)
            assertEquals("−20%", mark(17).orElseThrow().text().orElseThrow());
            assertTrue(mark(18).isEmpty());
            assertEquals("+30%", mark(19).orElseThrow().text().orElseThrow());
            assertEquals(1L, value("cheap", Long.class).orElseThrow());
            assertEquals(1L, value("over", Long.class).orElseThrow());
            assertEquals("Low", value("best", String.class).orElseThrow());
            assertEquals(20L, value("best_percent", Long.class).orElseThrow());
            assertTrue(value("view", String.class).isEmpty());
            assertEquals(1, lines().stream().filter(l -> l.contains("20% below usual price")).count());
        }
        assertTrue(game.alerts().isEmpty());
        assertTrue(warnings.isEmpty());
        settings.set(AuctionCompare.CHEAP_PERCENT, 25L);
        assertTrue(mark(17).isEmpty());
        settings.set(AuctionCompare.PERCENT_TEXT, false);
        assertTrue(mark(19).orElseThrow().text().isEmpty());
        settings.set(AuctionCompare.SLOTS, false);
        assertTrue(mark(19).isEmpty());
        settings.set(AuctionCompare.SLOTS, true);
        assertTrue(mark(19).isPresent());
        settings.set(AuctionCompare.TOOLTIP, false);
        assertFalse(lines().stream().anyMatch(l -> l.contains("Fair price:")));
        game.accept(new Facts.MenuClosed(container));
        assertTrue(value("over", Long.class).isEmpty());
        assertTrue(value("cheap", Long.class).isEmpty());
    }

    private void view() {
        assertTrue(open("BIN Auction View", button("Buy now", "Price: 1,450 coins"),
                item("Blade", "Buy it now: 1,450 coins")).width() > 0);
    }

    @Test
    void warnOncePerStageEvenIfConfirmHasNoPrice() {
        settings.set(AuctionCompare.SOUND, true);
        view();
        redraw();
        assertEquals("over", value("view", String.class).orElseThrow());
        assertEquals(45L, value("view_percent", Long.class).orElseThrow());
        assertTrue(mark(17).isPresent());
        assertEquals(mark(17), mark(31));
        assertEquals("view", warnings.getFirst().get("stage"));
        // A listing you only look at is marked, the message waits for the confirm screen.
        assertTrue(buttonSays().isEmpty(), "450 coins are no reason");
        game.accept(new Facts.MenuClosed(container));
        assertTrue(value("view", String.class).isEmpty());
        assertTrue(mark(31).isEmpty());
        now = now.plusSeconds(59);
        game.ticks(59 * 20);
        assertTrue(open("Confirm Purchase", button("Confirm", "Click to purchase!"), item("Blade")).width() > 0);
        redraw();
        assertTrue(mark(31).isPresent());
        assertEquals(2, warnings.size());
        assertEquals(Map.of("stage", "confirm", "item", "Blade", "item_id", "A", "price", 1450L,
                "percent", 45L, "ceiling", 1000d), warnings.getLast());
        assertTrue(game.alerts().isEmpty(), "small sums stay quiet");
    }

    private List<String> buttonSays() {
        return game.services().tooltips().menuLines(menu, menu.item(31).orElseThrow()).stream().map(l -> l.line().text()).toList();
    }

    /** No big message and no question: the button itself says it, on both pages, until the menu closes. */
    @Test
    void theButtonThatBuysSaysHowMuchTooMuch() {
        settings.set(AuctionCompare.SOUND, true);
        game.prices().lowestBin("A", 10_000_000).averageBin("A", 9_000_000, 9_000_000);
        String warning = "You pay 5M more than the lowest BIN of 10M";
        open("BIN Auction View", button("Buy now", "Price: 15,000,000 coins"), item("Blade", "Buy it now: 15,000,000 coins"));
        redraw();
        assertEquals(List.of(warning), buttonSays());
        assertTrue(game.alerts().isEmpty());
        game.accept(new Facts.MenuClosed(container));
        open("Confirm Purchase", button("Confirm", "Click to purchase!"), item("Blade"));
        redraw();
        assertEquals(List.of(warning), buttonSays());
        assertEquals(List.of("sound PING"), game.alerts());
        settings.set(AuctionCompare.ALERT, false);
        draw();
        assertTrue(buttonSays().isEmpty());
        settings.set(AuctionCompare.ALERT, true);
        game.accept(new Facts.MenuClosed(container));
        open("BIN Auction View", button("Buy now", "Price: 11,000,000 coins"), item("Blade", "Buy it now: 11,000,000 coins"));
        assertTrue(buttonSays().isEmpty(), "a fair price");
    }

    @Test
    void unmatchedConfirmIsSilent() {
        var ok = button("Confirm", "Cost: 1,450 coins");
        assertEquals(Size.ZERO, open("Confirm Purchase", ok, item("Blade")));
        view();
        assertEquals(Size.ZERO, open("Confirm Purchase", ok, item("Other")));
        assertEquals(Size.ZERO, open("Confirm Purchase", button("Confirm", "Cost: 2,000 coins"), item("Blade")));
        assertTrue(mark(31).isEmpty());
        now = now.plusSeconds(61);
        assertEquals(Size.ZERO, open("Confirm Purchase", ok, item("Blade")));
        assertTrue(mark(31).isEmpty());
        assertEquals(1, warnings.size());
    }

    @Test
    void priceRefreshAndUpgradeSettingsInvalidateCachedVerdicts() {
        var blade = ItemReader.read(ItemReader.parseJson("""
                {"id":"A","hot_potato_count":2}
                """), "Blade", List.of("Buy it now: 1,500 coins"), 1).orElseThrow();
        game.prices().bazaar("HOT_POTATO_BOOK", 400, 300);
        open("Auctions Browser", null, blade);
        assertTrue(mark(17).isEmpty());
        settings.set(AuctionCompare.UPGRADES, false);
        assertTrue(mark(17).isPresent());
        game.prices().lowestBin("A", 1450);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        assertTrue(mark(17).isEmpty());
        assertEquals(0L, value("over", Long.class).orElseThrow());
        settings.set(AuctionCompare.PANEL, false);
        settings.set(AuctionBrowser.PANEL, false);
        assertEquals(Size.ZERO, draw());
    }

    @Test
    void browserOwnsSummaryAndDimmedSlotsOnly() {
        open("Auctions Browser", null, item("Deal", "Buy it now: 500 coins"));
        var canvas = new TextCanvas(180, 80);
        game.services().menuPanels().drawList().replay(canvas);
        assertTrue(canvas.toString().contains("Auction deals"));
        assertFalse(canvas.toString().contains("Auctions"));
        settings.set(AuctionBrowser.MAX_PRICE, 400L);
        assertTrue(mark(17).orElseThrow().text().isEmpty());
        assertTrue(lines().stream().anyMatch(line -> line.contains("below usual price")));
        settings.set(AuctionBrowser.MAX_PRICE, 0L);
        assertEquals("−50%", mark(17).orElseThrow().text().orElseThrow());
        settings.set(AuctionBrowser.PANEL, false);
        redraw();
        canvas = new TextCanvas(180, 80);
        game.services().menuPanels().drawList().replay(canvas);
        assertTrue(canvas.toString().contains("Auctions"));
        view();
        assertEquals("over", value("view", String.class).orElseThrow());
    }

    @Test
    void matchingCostExpiresEvenWhenPageDoesNotChange() {
        settings.set(AuctionCompare.ALERT, false);
        view();
        open("Confirm Purchase", button("Confirm", "Cost: 1,450 coins"), item("Blade"));
        assertTrue(mark(31).isPresent());
        assertEquals(2, warnings.size());
        assertTrue(game.alerts().isEmpty());
        now = now.plusSeconds(61);
        game.ticks(20);
        assertEquals(Size.ZERO, draw());
        assertTrue(mark(31).isEmpty());
        assertTrue(value("view", String.class).isEmpty());
    }

    @Test
    void uncertainListings() {
        var pet = ItemReader.read(ItemReader.parseJson("""
                {"id":"PET","petInfo":{"type":"BEE","tier":"COMMON","exp":0}}
                """), "Bee", List.of("Buy it now: 2,000 coins"), 1).orElseThrow();
        game.prices().lowestBin("BEE;0", 1000).averageBin("BEE;0", 1000, 1000);
        open("BIN Auction View", null, pet);
        assertEquals(0x38F7768E, mark(17).orElseThrow().highlight().orElseThrow());
        assertTrue(lines().stream().anyMatch(l -> l.contains("pet level not counted")));
        settings.set(AuctionCompare.PETS, false);
        assertTrue(mark(17).isEmpty());
        open("Auction View", null, item("Blade", "Top bid: 1,600 coins"));
        assertTrue(lines().stream().anyMatch(l -> l.contains("bid can rise")));
        assertTrue(mark(17).isPresent());
        settings.set(AuctionCompare.CLASSIC, false);
        assertTrue(mark(17).isEmpty());
        assertTrue(game.alerts().isEmpty());
        assertTrue(warnings.isEmpty());
    }

    @Test
    void dealOncePerMenuAndUndercutOnlyForOwnBins() {
        var deal = item("Blade", "Buy it now: 600 coins");
        open("Auctions Browser", null, deal);
        redraw();
        assertEquals(List.of(Map.of("item", "Blade", "item_id", "A", "price", 600L, "typical", 1000d,
                "percent", -40L, "basis", "3d", "kind", "bin")), deals);
        open("Auctions: \"Blade\"", null, deal);
        assertEquals(2, deals.size());
        open("Manage Auctions", null, item("Blade", "Buy it now: 1,010 coins"), item("A", "Top bid: 200 coins"));
        assertEquals("+1%", mark(17).orElseThrow().text().orElseThrow());
        assertTrue(lines().stream().anyMatch(l -> l.contains("above lowest BIN") && l.contains("(+10)")));
        assertTrue(mark(18).isEmpty());
        settings.set(AuctionCompare.OWN, false);
        assertTrue(mark(17).isEmpty());
        settings.set(AuctionUndercut.PANEL, false);
        assertEquals(Size.ZERO, open("Create BIN Auction", null, deal));
        assertTrue(mark(17).isEmpty());
        assertTrue(value("cheap", Long.class).isEmpty());
    }

    private String panel() {
        var canvas = new TextCanvas(220, 100);
        game.services().menuPanels().drawList().replay(canvas);
        return canvas.toString();
    }

    @Test
    void theListingCardSaysFairCheapOrUnknown() {
        open("BIN Auction View", null, item("Blade", "Buy it now: 1,020 coins"));
        assertTrue(panel().contains("Fair +2%") && panel().contains("Lowest BIN"), panel());
        assertTrue(lines().contains("Fair price: 2% above usual price"), lines().toString());
        open("BIN Auction View", null, item("Blade", "Buy it now: 800 coins"));
        assertTrue(panel().contains("Cheap −20%"), panel());
        open("BIN Auction View", null, item("Blade", "Buy it now: 500 coins"));
        assertTrue(panel().contains("Steal −50%"), panel());
        var odd = ItemReader.read(ItemReader.parseJson("{\"id\":\"NOBODY_SELLS\"}"), "Odd",
                List.of("Buy it now: 500 coins"), 1).orElseThrow();
        open("BIN Auction View", null, odd);
        assertTrue(panel().contains("no market price") && !panel().contains("?") && !panel().contains("Unknown"), panel());
        assertEquals("unknown", value("view", String.class).orElseThrow());
        assertTrue(warnings.isEmpty() && game.alerts().isEmpty());
    }
}
