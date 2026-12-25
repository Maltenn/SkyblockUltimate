package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.BazaarFlip.*;
import static io.github.maltenn.skyblockultimate.features.items.BazaarMenusTest.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BazaarFlipTest {
    @TempDir Path folder;
    private Instant now = Instant.parse("2026-12-21T18:48:00Z");
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private final List<String> lines = new ArrayList<>();
    private final List<Map<String, Object>> bought = new ArrayList<>();
    private final List<Map<String, Object>> sold = new ArrayList<>();

    @BeforeEach
    void start() { start(true); }

    private void start(boolean watch) {
        var module = new GeneratedModule().modules().iterator().next();
        var features = module.features().stream().filter(f -> List.of("items.bazaar_flip", "items.bazaar_limit",
                "items.bazaar_watch", "items.bazaar_reorder").contains(f.id().value()) && (watch || !f.id().value().endsWith("_watch"))).toList();
        game = ReplayHarness.withServices(folder, () -> now,
                new ModuleDescriptor(module.id(), module.dependsOn(), features));
        settings = game.kernel().settings();
        values = game.session().values();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        values.observe(ValueKey.of("sbu.alert.line", String.class), text -> text.ifPresent(lines::add));
        var triggers = game.services().triggers();
        triggers.listen(Id.of("items.bazaar_flip_bought"), bought::add);
        triggers.listen(Id.of("items.bazaar_flip_sold"), sold::add);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void profile(int id) {
        chat("You are playing on profile: " + (id == 1 ? "Apple" : "Banana"));
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    private boolean panel(Menu menu) {
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        return panels.update(new MenuContents(Optional.of(menu), List.of()), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer())).width() > 0;
    }

    private <T> T get(ValueKey<T> key) { return values.get(key).orElseThrow(); }

    private void order() { chat("[Bazaar] Buy Order Setup! 5x Coal for 50 coins."); }
    private void claim() { chat("[Bazaar] Claimed 5x Coal worth 50 coins bought for 10 each!"); }
    private void sale() { chat("[Bazaar] Claimed 99 coins from selling 5x Coal at 20 each!"); }

    @Test
    void sharedRoutes() {
        profile(1);
        order();
        assertEquals(50L, get(LOCKED));
        assertEquals(50L, get(BazaarLimit.USED));
        claim();
        assertEquals(50L, get(STOCK));
        chat("[Bazaar] Sell Offer Setup! 5x Coal for 100 coins.");
        assertEquals(49L, get(EXPECTED));
        chat("Friend: [Bazaar] Claimed 99 coins from selling 5x Coal at 20 each!");
        assertTrue(sold.isEmpty());
        sale();
        assertEquals(0L, get(INVESTED));
        assertEquals(49L, get(PROFIT_SESSION));
        assertEquals(49L, get(PROFIT_TOTAL));
        assertEquals(98.0, get(RETURN_PERCENT));
        assertEquals(1L, get(TAX_SESSION));
        assertEquals(1L, get(TAX_TOTAL));
        assertEquals(1L, get(SALES));
        assertEquals("Coal", get(BEST_ITEM));
        assertEquals(List.of(Map.of("item", "Coal", "amount", 5L, "cost", 50.0, "kind", "order")), bought);
        assertEquals(List.of(Map.of("item", "Coal", "amount", 5L, "cost", 50.0, "kind", "offer",
                "profit", 49.0, "revenue", 99.0, "percent", 98.0, "tax", 1.0,
                "tax_known", true, "exact", true)), sold);
        assertEquals(List.of("Flip profit · Coal · +49 (98%)"), lines);
        assertTrue(get(CARD).draw().toString().contains("1.25% assumed"));
        settings.set(SALE_LINE, false);
        claim();
        chat("[Bazaar] Sold 5x Coal for 0.5 coins!");
        assertEquals(2, sold.size());
        assertEquals(1, lines.size());
        assertTrue(get(CARD).profit() < 0);
        chat("[Bazaar] Cancelled! Refunded 123 coins from cancelling Buy Order!");
        assertTrue(get(CARD).draw().toString().contains("Some orders were missed"));
        chat("[Bazaar] Sell Offer Setup! 5x Coal for 100 coins.");
        chat("[Bazaar] Cancelled! Refunded 5x Coal from cancelling Sell Offer!");
        assertEquals("Coal", get(BazaarReorder.ITEM));
    }

    private void menuTax() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Co-op Bazaar Orders"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(10, "minecraft:wheat", null, 1,
                GameText.of("BUY Wheat"), List.of(GameText.of("Order amount: 64x"),
                GameText.of("Price per unit: 5 coins"), GameText.of("Current tax: 1%"))))));
        game.accept(new Facts.MenuClosed(1));
    }

    @Test
    void taxAndRestart() {
        profile(1);
        assertEquals(1.25, get(TAX_PERCENT));
        menuTax();
        assertEquals(1.0, get(TAX_PERCENT));
        assertEquals(320L, get(LOCKED));
        claim();
        chat("[Bazaar] Sold 2x Coal for 100 coins!");
        assertEquals(79L, get(PROFIT_SESSION));
        assertEquals(1.0, sold.getFirst().get("tax"));
        assertTrue(get(CARD).draw().toString().contains("1%"));
        assertFalse(get(CARD).draw().toString().contains("assumed"));
        game.services().flush();
        healthy();
        start();
        profile(1);
        assertEquals(79L, get(PROFIT_TOTAL));
        assertEquals(0L, get(PROFIT_SESSION));
        assertEquals(30L, get(STOCK));
        assertEquals(1.0, get(TAX_PERCENT));
        profile(2);
        assertEquals(0L, get(STOCK));
        assertEquals(0L, get(PROFIT_TOTAL));
        assertEquals(1.25, get(TAX_PERCENT));
        profile(1);
        assertEquals(30L, get(STOCK));
    }

    @Test
    void queuedAndReset() {
        claim();
        sale();
        assertTrue(values.get(PROFIT_TOTAL).isEmpty());
        profile(1);
        assertEquals(49L, get(PROFIT_TOTAL));
        profile(2);
        assertEquals(0L, get(PROFIT_TOTAL));
        assertEquals(1, sold.size());
        profile(1);
        claim();
        sale();
        settings.set(RESET_SESSION, true);
        assertFalse(settings.get(RESET_SESSION));
        assertEquals(0L, get(PROFIT_SESSION));
        assertEquals(98L, get(PROFIT_TOTAL));
        assertTrue(values.get(BEST_ITEM).isEmpty());
        claim();
        settings.set(RESET_ALL, true);
        assertFalse(settings.get(RESET_ALL));
        assertEquals(0L, get(PROFIT_TOTAL));
        assertEquals(0L, get(STOCK));
        assertTrue(values.get(CARD).isEmpty());
    }

    @Test
    void expiryWhileVisibleAndUnknownTax() {
        profile(1);
        claim();
        settings.set(STOCK_DAYS, 1L);
        now = now.plusSeconds(86460);
        game.ticks(1200);
        assertEquals(0L, get(STOCK));
        assertTrue(values.get(CARD).isEmpty());
        sale();
        assertTrue(sold.isEmpty());
        claim();
        chat("[Bazaar] Claimed 100 coins from selling 5x Coal at 20 each!");
        assertEquals(50L, get(PROFIT_SESSION));
        assertEquals(50, get(CARD).kept());
        assertEquals(1, get(CARD).noCost());
        assertTrue(get(CARD).unknownTax());
        assertTrue(values.get(TAX_SESSION).isEmpty());
        assertTrue(values.get(TAX_TOTAL).isEmpty());
        now = now.plusSeconds(600);
        game.ticks(1200);
        assertTrue(values.get(CARD).isEmpty());
    }

    @Test
    void standaloneAndPanel() {
        healthy();
        start(false);
        profile(1);
        order();
        assertEquals(50L, get(INVESTED));
        assertTrue(values.get(BazaarWatch.COINS).isEmpty());
        var product = menu("Farming ➜ Wheat");
        assertFalse(panel(product), "off by default: the price graph has this side");
        settings.set(PANEL, true);
        assertTrue(panel(product));
        assertFalse(panel(menu("Storage")));
        settings.set(PANEL, false);
        assertFalse(panel(product));
        settings.set(Setting.toggle("items.bazaar_flip.enabled", true), false);
        game.kernel().features().refresh();
        for (var key : List.of(INVESTED, STOCK, LOCKED, EXPECTED, STOCK_NOW, PROFIT_SESSION, PROFIT_TOTAL,
                TAX_SESSION, TAX_TOTAL, TAX_PERCENT, PER_HOUR, SALES, RETURN_PERCENT, BEST_ITEM, CARD)) {
            assertTrue(values.get(key).isEmpty());
        }
    }

    @Test
    void cardShowsAfterATradeAndThenWaits() {
        profile(1);
        order();
        assertTrue(get(RECENT));
        String card = get(CARD).draw().toString();
        for (String zero : List.of("Profit", "Total", "Per hour", "Stock now")) assertFalse(card.contains(zero), zero);
        now = now.plusSeconds(601);
        game.ticks(1200);
        assertTrue(values.get(RECENT).isEmpty(), "coins waiting in an order are not news");
        assertTrue(values.get(CARD).isPresent(), "the details key still shows it");
    }
}
