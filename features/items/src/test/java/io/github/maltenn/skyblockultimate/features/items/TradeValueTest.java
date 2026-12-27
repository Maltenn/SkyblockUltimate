package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static io.github.maltenn.skyblockultimate.features.items.TradeSlotsTest.*;
import static org.junit.jupiter.api.Assertions.*;

class TradeValueTest {
    @TempDir Path folder;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private final ElementLayout layout = new ElementLayout(new FixedWidthMeasurer());
    private final Map<String, List<Map<String, Object>>> events = new HashMap<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.prices().lowestBin("A", 10000000).lowestBin("B", 12000000);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        chat("You are playing on profile: Apple");
        game.services().triggers().listenAll((id, fields) ->
                events.computeIfAbsent(id.value(), ignored -> new ArrayList<>()).add(fields));
    }

    @AfterEach
    void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    private <T> Optional<T> value(String key, Class<T> type) {
        return game.session().values().get(ValueKey.of("trade." + key, type));
    }

    private Size draw(Menu menu, List<SkyblockItem> items) {
        return game.services().menuPanels().update(new MenuContents(Optional.of(menu), items), Themes.MODERN, layout);
    }

    private Menu offer(String other) {
        var slots = new ArrayList<>(List.of(new SlotItem(0, "paper", "A", 1, GameText.of("A"), List.of()),
                new SlotItem(6, "paper", null, 1, GameText.of("1M coins"), List.of())));
        var items = new ArrayList<>(List.of(item("A", "A", 1)));
        if (other != null) {
            slots.add(new SlotItem(5, "paper", other, 1, GameText.of(other), List.of()));
            items.add(item(other, other, 1));
        }
        game.accept(new Facts.MenuContents(1, slots));
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        assertEquals("player_trade", menu.type());
        assertTrue(draw(menu, items).height() > 0);
        return menu;
    }

    private void open() { game.accept(new Facts.MenuOpened(1, GameText.of("You       Player"), 45)); }

    @Test
    void throughMenuAndChat() {
        var outside = new Menu("unknown", "Outside", Optional.empty(), 45, List.of());
        assertEquals(Size.ZERO, draw(outside, List.of(item("A", "A", 1))));
        assertEquals(Size.ZERO, draw(menu(), List.of()));
        open();
        offer("B");
        assertEquals(List.of(Map.of("partner", "Player")), events.get("trade.opened"));
        assertTrue(value("open", Boolean.class).orElseThrow());
        assertEquals("Player", value("partner", String.class).orElseThrow());
        assertEquals(10000000d, value("give_value", Double.class).orElseThrow());
        assertEquals(13000000d, value("get_value", Double.class).orElseThrow());
        assertEquals(3000000d, value("net", Double.class).orElseThrow());
        assertEquals(30d, value("net_percent", Double.class).orElseThrow());
        assertEquals(1000000L, value("get_coins", Long.class).orElseThrow());
        assertEquals(0L, value("give_coins", Long.class).orElseThrow());
        assertTrue(value("changed_seconds", Long.class).isEmpty());
        offer(null);
        assertEquals(Map.of("side", "them", "partner", "Player", "removed", "B", "added", "",
                "value_change", -12000000d, "coins_change", 0L), events.get("trade.changed").getFirst());
        assertEquals(Map.of("partner", "Player", "net", -9000000d, "percent", -90d),
                events.get("trade.bad_deal").getFirst());
        assertEquals(0L, value("changed_seconds", Long.class).orElseThrow());
        var added = offer("B");
        var overlays = game.services().slotOverlays();
        var slot = added.item(5).orElseThrow();
        assertEquals(SlotDecoration.text("!", SlotText.RED), overlays.menuSlotDecoration(slot, added).orElseThrow());
        assertTrue(overlays.menuSlotDecoration(slot, outside).isEmpty());
        offer(null);
        assertEquals(1, Collections.frequency(game.alerts(), "sound PING"));
        assertTrue(game.alerts().contains("title Their offer dropped by 12M"));
        now = now.plusSeconds(3);
        offer("B");
        offer(null);
        assertEquals(2, Collections.frequency(game.alerts(), "sound PING"));
        game.accept(new Facts.MenuClosed(1));
        for (String key : List.of("give_value", "get_value", "net", "net_percent")) assertTrue(value(key, Double.class).isEmpty());
        for (String key : List.of("give_coins", "get_coins", "changed_seconds", "unpriced")) assertTrue(value(key, Long.class).isEmpty());
        assertTrue(value("open", Boolean.class).isEmpty());
        assertTrue(value("partner", String.class).isEmpty());
        chat("Trade completed with [VIP+] Player!");
        assertEquals(List.of(Map.of("partner", "Player", "give", 10000000d, "get", 1000000d,
                "net", -9000000d, "unpriced", 0L)), events.get("trade.completed"));
        open();
        var missing = offer("X");
        assertEquals(1L, value("unpriced", Long.class).orElseThrow());
        assertEquals(SlotDecoration.text("?", SlotText.GOLD),
                overlays.menuSlotDecoration(missing.item(5).orElseThrow(), missing).orElseThrow());
        chat("Trade completed with Player!");
        game.accept(new Facts.MenuClosed(1));
        assertEquals(2L, value("session_count", Long.class).orElseThrow());
        assertEquals(-18000000d, value("session_net", Double.class).orElseThrow());
        chat("You are playing on profile: Banana");
        assertEquals(0L, value("session_count", Long.class).orElseThrow());
        assertEquals(0d, value("session_net", Double.class).orElseThrow());
    }

    @Test
    void sessionRunsOnAcrossWarps() {
        String id = "00000000-0000-0000-0000-000000000001";
        game.warp("mini1", "hub", "Apple", id);
        open();
        offer("B");
        game.accept(new Facts.MenuClosed(1));
        chat("Trade completed with Player!");
        assertEquals(1L, value("session_count", Long.class).orElseThrow());
        game.warp("mini2", "dynamic", "Apple", id);
        assertEquals(1L, value("session_count", Long.class).orElseThrow());
        assertEquals(3000000d, value("session_net", Double.class).orElseThrow());
        game.warp("mini3", "dynamic", "Banana", id.replace('1', '2'));
        assertEquals(0L, value("session_count", Long.class).orElseThrow());
    }

    @Test
    void verdicts() {
        check(12000000, "+2M (+20%)", Tone.SUCCESS);
        check(9500000, "−500k (−5%)", Tone.WARNING);
        check(9000000, "−1M (−10%)", Tone.DANGER);
        var settings = game.kernel().services().get(Settings.class);
        var watch = new TradeWatch();
        watch.open("Player");
        var initial = TradeQuote.of(menu(slot(0, null, "10M coins")), List.of(), game.prices(), null);
        watch.accept(initial, now);
        var quote = TradeQuote.of(menu(slot(0, null, "10M coins"), slot(5, "X", "Rare")),
                List.of(item("X", "Rare", 1)), game.prices(), null);
        watch.accept(quote, now);
        assertEquals(Ui.card(Ui.header(null, "Trade", Ui.value("−10M", Tone.INFO)), List.of(
                Ui.row("You give", "10M", Tone.NEUTRAL), Ui.row("Coins", "10M"), Ui.row("You get", "0+", Tone.NEUTRAL),
                Ui.chip("Changed 3s ago", Tone.DANGER), Ui.hint("+Rare"),
                Ui.value("No price for", Tone.WARNING), Ui.hint("Rare"), Ui.hint("Prices may be out of date"))),
                TradeValue.content(quote, watch, settings, game.prices(), now.plusSeconds(3)));
    }

    private void check(int coins, String label, Tone tone) {
        var q = TradeQuote.of(menu(slot(0, null, "10M coins"), slot(5, null, coins + " coins")), List.of(), game.prices(), null);
        assertEquals(Ui.card(Ui.header(null, "Trade", Ui.value(label, tone)), List.of(
                Ui.row("You give", "10M", Tone.NEUTRAL), Ui.row("Coins", "10M"),
                Ui.row("You get", Format.coins(coins), Tone.NEUTRAL), Ui.row("Coins", Format.coins(coins)))),
                TradeValue.content(q, new TradeWatch(), game.kernel().services().get(Settings.class), game.prices(), now));
    }

    private String shown(Menu menu, List<SkyblockItem> items) {
        game.services().menuPanels().refresh(); // the game does this once a second
        draw(menu, items);
        var canvas = new TextCanvas(220, 120);
        game.services().menuPanels().drawList().replay(canvas);
        return canvas.toString();
    }

    @Test
    void longOffersAreAddedUpAndOldPricesNamed() {
        now = now.plusSeconds(100_000);
        for (var source : List.of(now.minusSeconds(45 * 60), now.minusSeconds(3 * 3600))) {
            game.prices().binUpdated(source);
            game.prices().bazaarUpdated(source);
            game.kernel().services().get(Settings.class).set(TradeValue.ROWS, 1L);
            open();
            var slots = List.of(new SlotItem(0, "paper", "A", 1, GameText.of("A"), List.of()),
                    new SlotItem(5, "paper", "B", 1, GameText.of("B"), List.of()),
                    new SlotItem(6, "paper", "A", 1, GameText.of("A"), List.of()),
                    new SlotItem(7, "paper", "A", 1, GameText.of("A"), List.of()));
            game.accept(new Facts.MenuContents(1, slots));
            var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
            String text = shown(menu, List.of(item("A", "A", 1), item("B", "B", 1), item("A", "A", 1), item("A", "A", 1)));
            assertTrue(text.contains("+2 more") && text.contains("20M"), text);
            assertTrue(text.contains(source.equals(now.minusSeconds(3 * 3600)) ? "Prices 3h old" : "Prices 45m old"), text);
            game.accept(new Facts.MenuClosed(1));
        }
    }

    @Test
    void coinsTakenBackAreAnnounced() {
        open();
        offer("B");
        var slots = List.of(new SlotItem(0, "paper", "A", 1, GameText.of("A"), List.of()),
                new SlotItem(5, "paper", "B", 1, GameText.of("B"), List.of()));
        game.accept(new Facts.MenuContents(1, slots));
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        String text = shown(menu, List.of(item("A", "A", 1), item("B", "B", 1)));
        assertTrue(text.contains("−Coins 1M") && text.contains("Changed 0s ago"), text);
        assertEquals(-1000000L, events.get("trade.changed").getLast().get("coins_change"));
        chat("Trade completed with Player!");
        game.accept(new Facts.MenuClosed(1));
    }

    private Menu current() {
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private String showOffer(SkyblockItem... items) {
        var slots = new ArrayList<SlotItem>();
        for (var item : items) {
            slots.add(new SlotItem(5 + slots.size(), "paper", item.id(), item.count(), GameText.of(item.name()), List.of()));
        }
        game.accept(new Facts.MenuContents(1, slots));
        return shown(current(), List.of(items));
    }

    private Optional<SlotDecoration> mark(int slot) {
        return game.services().slotOverlays()
                .menuSlotDecoration(current().item(slot).orElseThrow(), current());
    }

    private void closeTrade() { game.accept(new Facts.MenuClosed(1)); }

    private void cancelAndReopen() {
        chat("You cancelled the trade!");
        closeTrade();
        open();
    }

    @Test
    void repeatedSwitchesUseLatestOfferAndFollowSlots() {
        open();
        var original = item("B", "Blade", 1);
        var copy = item("A", "Cheap Blade", 1);
        var fake = item("X", "Blade", 1);
        showOffer(original);
        cancelAndReopen();
        String text = showOffer(copy);
        assertTrue(text.contains("Not the same as before") && text.contains("−Blade") && text.contains("+Cheap Blade"), text);
        assertEquals(List.of(Map.of("partner", "Player", "added", "Cheap Blade", "removed", "Blade",
                "value_change", -2000000d, "coins_change", 0L)), events.get("trade.switched"));
        now = now.plusSeconds(15);
        showOffer(copy);
        assertEquals(SlotDecoration.text("!", SlotText.RED), mark(5).orElseThrow());
        showOffer(original);
        assertTrue(mark(5).isEmpty());
        showOffer(copy);
        assertEquals(1, Collections.frequency(game.alerts(), "sound PING"));
        cancelAndReopen();
        showOffer(fake);
        assertEquals(2, events.get("trade.switched").size());
        assertEquals("Cheap Blade", events.get("trade.switched").getLast().get("removed"));
        assertEquals(2, Collections.frequency(game.alerts(), "sound PING"));
        assertEquals(0L, value("session_count", Long.class).orElseThrow());
    }

    @Test
    void closeAloneAndEqualValueLookalike() {
        game.prices().lowestBin("A", 12000000);
        open();
        showOffer(item("B", "Blade", 1));
        closeTrade();
        open();
        var copy = item("A", "Shiny BLADE", 1);
        showOffer(copy);
        assertFalse(events.containsKey("trade.switched"));
        now = now.plusSeconds(6);
        showOffer(copy);
        assertEquals(0d, events.get("trade.switched").getFirst().get("value_change"));
        assertTrue(game.alerts().contains("title Trade offer switched"));
    }

    @Test
    void refillInReverseOrderPriceRefreshAndBetterOfferAreQuiet() {
        open();
        var a = item("A", "First", 1);
        var b = item("B", "Second", 1);
        showOffer(a, b);
        cancelAndReopen();
        game.prices().lowestBin("B", 5000000);
        showOffer();
        for (String text : List.of(showOffer(b), showOffer(b, a), showOffer(b, a, a))) {
            assertFalse(text.contains("Changed") || text.contains("Not the same"), text);
        }
        assertTrue(mark(5).isEmpty());
        assertTrue(mark(6).isEmpty());
        assertTrue(events.containsKey("trade.changed"));
        assertTrue(value("changed_seconds", Long.class).isPresent());
        cancelAndReopen();
        game.prices().lowestBin("C", 30000000);
        showOffer(item("C", "Better", 1));
        assertFalse(events.containsKey("trade.switched"));
        assertTrue(game.alerts().isEmpty(), game.alerts().toString());
    }

    @Test
    void unpricedReplacementWarnsBelowThresholdAndRespectsAlertSetting() {
        var settings = game.kernel().services().get(Settings.class);
        settings.set(TradeValue.MIN, 20000000L);
        open();
        showOffer(item("B", "Blade", 1));
        cancelAndReopen();
        showOffer(item("X", "Unknown", 1));
        assertEquals(1, Collections.frequency(game.alerts(), "sound PING"));
        now = now.plusSeconds(4);
        settings.set(TradeValue.ALERT, false);
        cancelAndReopen();
        showOffer(item("Y", "Other", 1));
        assertEquals(2, events.get("trade.switched").size());
        assertEquals(1, Collections.frequency(game.alerts(), "sound PING"));
    }

    @Test
    void smallerCoinOfferMarksTheMoney() {
        open();
        offer("B");
        cancelAndReopen();
        game.accept(new Facts.MenuContents(1, List.of(
                new SlotItem(5, "paper", "B", 1, GameText.of("B"), List.of()),
                new SlotItem(7, "paper", null, 1, GameText.of("20 coins"), List.of()))));
        String text = shown(current(), List.of(item("B", "B", 1)));
        assertTrue(text.contains("−Coins"), text);
        assertEquals(-999980L, events.get("trade.switched").getFirst().get("coins_change"));
        assertTrue(mark(5).isEmpty());
        assertEquals(SlotDecoration.text("!", SlotText.RED), mark(7).orElseThrow());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void itemsBackBeforeTheCoinsIsStillARefill() {
        open();
        offer("B");
        cancelAndReopen();
        String text = showOffer(item("B", "B", 1));
        assertTrue(text.contains("Last time also: ") && text.contains("coins"), text);
        assertFalse(text.contains("Not the same"), text);
        assertFalse(events.containsKey("trade.switched"));
        assertTrue(game.alerts().isEmpty(), game.alerts().toString());
        text = shown(offer("B"), List.of(item("A", "A", 1), item("B", "B", 1)));
        assertFalse(text.contains("Last time also") || text.contains("Not the same"), text);
        assertFalse(events.containsKey("trade.switched"));
    }

    @Test
    void takingAnItemBackOutDuringARefillWarns() {
        open();
        showOffer(item("B", "Blade", 1), item("A", "Extra", 1));
        cancelAndReopen();
        showOffer(item("B", "Blade", 1));
        assertTrue(game.alerts().isEmpty(), game.alerts().toString());
        showOffer();
        assertTrue(game.alerts().contains("title Their offer dropped by 12M"), game.alerts().toString());
        String text = showOffer(item("A", "Extra", 1));
        assertTrue(text.contains("Last time also: Blade"), text);
        assertEquals(1, Collections.frequency(game.alerts(), "sound PING"));
    }

    @Test
    void aSwitchRightAfterADropIsStillSaid() {
        open();
        showOffer(item("B", "Blade", 1));
        cancelAndReopen();
        showOffer(item("B", "Blade", 1));
        showOffer();
        assertTrue(game.alerts().contains("title Their offer dropped by 12M"), game.alerts().toString());
        now = now.plusSeconds(1);
        showOffer(item("A", "Blade", 1));
        assertEquals(1, Collections.frequency(game.alerts(), "title Trade offer switched"), game.alerts().toString());
    }

    @Test
    void anItemThatStaysAwayIsNamedCalmly() {
        open();
        showOffer(item("A", "First", 1), item("B", "Second", 1));
        cancelAndReopen();
        assertFalse(showOffer().contains("Last time"));
        assertTrue(showOffer(item("A", "First", 1)).contains("Last time also: Second"));
        assertTrue(game.alerts().isEmpty(), game.alerts().toString());
    }

    @Test
    void completionClearsComparisonEvenWhenItTrailsTheNextOpen() {
        for (boolean early : List.of(true, false)) {
            open();
            offer("B");
            if (early) chat("Trade completed with Player!");
            closeTrade();
            open();
            offer("A");
            if (!early) chat("Trade completed with Player!");
            now = now.plusSeconds(6);
            offer("A");
            assertFalse(events.containsKey("trade.switched"));
            assertEquals(13000000d, events.get("trade.completed").getLast().get("get"));
            chat("Player cancelled the trade!");
            closeTrade();
        }
        assertEquals(2L, value("session_count", Long.class).orElseThrow());
    }

    @Test
    void profileChangeAndWarpForgetThePreviousOffer() {
        String id = "00000000-0000-0000-0000-000000000001";
        open();
        offer("B");
        closeTrade();
        chat("You are playing on profile: Banana");
        now = now.plusSeconds(6);
        open();
        offer("A");
        closeTrade();
        game.warp("mini1", "hub", "Apple", id);
        open();
        offer("B");
        closeTrade();
        game.warp("mini2", "dynamic", "Apple", id);
        now = now.plusSeconds(6);
        open();
        offer("A");
        assertFalse(events.containsKey("trade.switched"));
    }
}
