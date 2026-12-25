package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.BazaarFill.*;
import static io.github.maltenn.skyblockultimate.features.items.OrderBook.HOUR;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.BazaarBook;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BazaarFillTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private long now = 100 * HOUR;
    private final List<String> lines = new ArrayList<>();
    private final List<Map<String, Object>> edges = new ArrayList<>(), gone = new ArrayList<>();

    @BeforeEach void start() {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.prices().name("WHEAT", "Wheat");
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        game.services().triggers().listenAll((id, data) -> {
            if (id.value().equals("items.bazaar_fill_status")) edges.add(data);
            if (id.equals(LIKELY_FILLED.id())) gone.add(data);
        });
        profile(1);
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.alerts().isEmpty(), game.alerts().toString());
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }

    private void profile(int id) {
        chat("You are playing on profile: " + (id == 1 ? "Apple" : "Banana"));
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    private void read(int filled) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Your Bazaar Orders"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(10, "minecraft:wheat", null, 1,
                GameText.of("BUY Wheat"), List.of(GameText.of("Order amount: 64x"),
                GameText.of("Price per unit: 5 coins"), GameText.of("Filled: " + filled + "/64"))))));
        game.accept(new Facts.MenuClosed(1));
        game.ticks(2);
    }

    private void refresh(double price) {
        game.prices().bazaar("WHEAT", 8, price);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
    }

    private String row() { return values.get(TEXT).orElseThrow(); }

    // Made-up top levels, including the remaining quantity of our own order.
    private void product(String... lore) {
        game.accept(new Facts.MenuOpened(2, GameText.of("Farming ➜ Wheat"), 36));
        game.accept(new Facts.MenuContents(2, List.of(new SlotItem(10, "minecraft:paper", null, 1,
                GameText.of("Create Buy Order"), List.of(lore).stream().map(GameText::of).toList()))));
    }

    /** As the platform asks: for the icon in the open menu. It has no SkyBlock id. */
    private List<Tooltips.MenuLine> marks(String name) {
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        return menu.item(name).map(icon -> game.services().tooltips().menuLines(menu, icon)).orElse(List.of());
    }

    private List<String> tips(String name) {
        return marks(name).stream().map(mark -> mark.line().text()).filter(t -> t.startsWith("Your 64x")).toList();
    }

    @Test void readingToRangeThenGoneAndCorrected() {
        read(0);
        assertEquals(1L, values.get(ESTIMATED).orElseThrow());
        assertTrue(row().contains("0/64 filled · Exact"));
        assertTrue(values.get(PRICE_AGE_MINUTES).isEmpty());
        now += 61000;
        game.ticks(1200);
        assertTrue(row().contains("No estimate yet"));
        refresh(5);
        assertEquals(1L, values.get(FILLING).orElseThrow());
        assertTrue(row().contains("~0–64/64 filled · Filling"));
        assertEquals(List.of(Map.of("from", "UNKNOWN", "to", "FILLING", "side", "buy",
                "item", "Wheat", "low", 0L, "high", 64L)), edges);
        now += HOUR - 61000;
        read(32);
        assertTrue(row().contains("32/64 filled · Exact"));
        assertEquals(1, edges.size());
        now += HOUR / 2;
        product("5 coins each | 32x in 1 order");
        refresh(5);
        assertTrue(row().contains("~40–56/64 filled · ~10m–1h left"), row());
        assertEquals(10L, values.get(NEXT_ETA_MINUTES).orElseThrow());
        now += 300000;
        refresh(4.9);
        refresh(4.9);
        assertEquals(1L, values.get(LIKELY_FILLED).orElseThrow());
        assertEquals(List.of(Map.of("side", "buy", "item", "Wheat", "amount", 64L, "price", 5.0)), gone);
        assertTrue(lines.isEmpty());
        read(38);
        assertTrue(row().contains("38/64 filled · Exact"));
        assertTrue(values.get(NEXT_ETA_MINUTES).isEmpty());
        refresh(4.9);
        assertTrue(row().contains("Exact"));
        assertEquals(1, gone.size());
    }

    @Test void alertOnceAcrossRestart() {
        game.kernel().settings().set(ALERT_LIKELY_FILLED, true);
        read(0);
        now += HOUR;
        refresh(4.9);
        now += 300000;
        refresh(4.9);
        assertEquals(List.of("Probably filled · Wheat"), lines);
        game.services().flush();
        healthy();
        start();
        game.kernel().settings().set(ALERT_LIKELY_FILLED, true);
        now += HOUR;
        refresh(4.9);
        assertEquals(1, lines.size());
        assertEquals(1, gone.size());
        assertEquals(1L, values.get(LIKELY_FILLED).orElseThrow());
        refresh(5);
        refresh(4.9);
        assertEquals(2, gone.size());
        assertEquals(1, lines.size());
    }

    @Test void sellSetupAndRefreshDuringDebounce() {
        chat("[Bazaar] Sell Offer Setup! 64x Wheat for 320 coins!");
        now += 1000;
        game.prices().bazaar("WHEAT", 5, 4);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        game.ticks(2);
        assertEquals(1L, values.get(FILLING).orElseThrow());
        game.accept(new Facts.MenuOpened(2, GameText.of("Farming ➜ Wheat"), 36));
        game.accept(new Facts.MenuContents(2, List.of(new SlotItem(11, "minecraft:paper", null, 1,
                GameText.of("Create Sell Offer"), List.of(GameText.of("5 coins | 75x in 3 offers"))))));
        assertTrue(tips("Create Sell Offer").getFirst().contains("~0–11 ahead"));
        assertTrue(tips("Create Buy Order").isEmpty());
        now += 300000;
        refresh(4);
        assertEquals("sell", gone.getFirst().get("side"));
    }

    @Test void productOnlyAndReadOnly() {
        read(12);
        now += HOUR;
        refresh(6);
        assertEquals(1L, values.get(QUEUED).orElseThrow());
        var watch = game.services().trackers().tracker(Id.of("items.bazaar_watch"));
        String original = watch.label("book").orElseThrow();
        product("Unit cost: 6 coins");
        assertTrue(tips("Create Buy Order").isEmpty());
        product("6 coins | 1,200x in 3 orders", "5 coins | 52x in 1 order");
        assertTrue(tips("Create Buy Order").getFirst().contains("~1.2k ahead"));
        assertTrue(tips("Create Sell Offer").isEmpty());
        assertTrue(tips("Buy Instantly").isEmpty());
        game.kernel().settings().set(TOOLTIP, false);
        assertTrue(tips("Create Buy Order").isEmpty());
        game.kernel().settings().set(TOOLTIP, true);
        now += 2 * HOUR;
        game.ticks(1200);
        assertEquals(120L, values.get(PRICE_AGE_MINUTES).orElseThrow());
        game.kernel().settings().set(DEPTH_MAX_HOURS, 1L);
        assertTrue(tips("Create Buy Order").isEmpty());
        assertEquals(original, watch.label("book").orElseThrow());
    }

    @Test void switchesAndChat() {
        read(0);
        assertTrue(row().contains("Exact"));
        profile(2);
        assertTrue(values.get(TEXT).isEmpty());
        assertEquals(0L, values.get(ESTIMATED).orElseThrow());
        profile(1);
        assertTrue(row().contains("Exact"));
        var orders = Setting.toggle("items.bazaar_watch.enabled", true);
        game.kernel().settings().set(orders, false);
        assertTrue(values.get(ESTIMATED).isEmpty());
        assertTrue(values.get(TEXT).isEmpty());
        assertTrue(content(values).toString().contains("Turn on Bazaar order alerts"));
        game.kernel().settings().set(orders, true);
        game.kernel().features().refresh();
        assertTrue(row().contains("Exact"));
        chat("[Bazaar] Buy Order Cancelled! Refunded 320 coins!");
        game.ticks(2);
        assertTrue(values.get(TEXT).isEmpty());
        game.kernel().settings().set(Setting.toggle("items.bazaar_fill.enabled", true), false);
        game.kernel().features().refresh();
        for (var key : List.of(ESTIMATED, LIKELY_FILLED, FILLING, QUEUED, PRICE_AGE_MINUTES, NEXT_ETA_MINUTES))
            assertTrue(values.get(key).isEmpty());
        assertSame(Element.EMPTY, content(values));
    }

    private void book(long bids, long better, long soldPerWeek) {
        var levels = new ArrayList<BazaarBook.Level>();
        if (better > 0) levels.add(new BazaarBook.Level(6, better, 3));
        if (bids > 0) levels.add(new BazaarBook.Level(5, bids, 2));
        levels.add(new BazaarBook.Level(4, 900, 5));
        game.prices().bazaarBook("WHEAT", new BazaarBook(levels, List.of(), soldPerWeek, 999_999, Instant.ofEpochMilli(now)));
        refresh(better > 0 ? 6 : 5);
    }

    @Test void liveBookKeepsTheQueueBetweenProductPageVisits() {
        read(0);
        now += HOUR;
        product("6 coins | 1,200x in 3 orders", "5 coins | 64x in 1 order");
        assertTrue(row().contains("No estimate yet"), row());
        game.accept(new Facts.MenuClosed(2));
        now += HOUR;
        // 168 a week is one an hour: the market, not a guess, says how long this takes.
        book(84, 300, 168);
        assertTrue(row().contains("~300–320 ahead"), row());
        assertEquals(300L, values.get(AHEAD).orElseThrow());
        assertEquals((300 + 64) * 60 * 2 / 3, values.get(NEXT_ETA_MINUTES).orElseThrow(), 1);
        now += HOUR;
        book(40, 0, 168);
        assertTrue(row().contains("~24/64 filled"), row());
        assertTrue(values.get(AHEAD).isEmpty());
        now += HOUR;
        book(0, 300, 168);
        assertTrue(row().contains("Likely done"), row());
    }

    @Test void marksYourOwnOrdersUnderTheirPrice() {
        read(24);
        now += 61000;
        product("Create an order", "Top Orders:", "- 6 coins each | 1,200x in 3 orders", "- 5 coins each | 52x in 1 order",
                "", "Click to setup!");
        var marks = marks("Create Buy Order");
        assertEquals(List.of(3, 3), marks.stream().map(Tooltips.MenuLine::after).toList());
        assertEquals("  Yours: 40x", marks.getFirst().line().text());
        assertTrue(marks.getLast().line().text().startsWith("Your 64x at 5"), marks.toString());
        // The same price reached with rounding, not a neighbour.
        product("- 5.1 coins each | 52x in 1 order");
        assertEquals(1, marks("Create Buy Order").size());
        assertTrue(marks("Buy Instantly").isEmpty());
    }
}
