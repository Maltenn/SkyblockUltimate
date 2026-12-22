package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.BazaarGraph.*;
import static io.github.maltenn.skyblockultimate.features.items.BazaarGraphViewTest.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.BazaarBook;
import io.github.maltenn.skyblockultimate.api.price.Prices.Refresh;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BazaarGraphTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Instant now = NOW;
    private Settings settings;
    private Values values;

    @BeforeEach void start() {
        var module = new GeneratedModule().modules().iterator().next();
        var graph = module.features().stream().filter(f -> f.id().value().equals("items.bazaar_graph")).toList();
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(), graph));
        settings = game.kernel().settings();
        values = game.session().values();
        game.prices().name("WHEAT", "Wheat").bazaar("WHEAT", 10, 8).bazaarBook("WHEAT", BOOK)
                .bazaarHistory("WHEAT", DAY, POINTS);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.alerts().isEmpty());
    }

    private void open() {
        game.accept(new Facts.MenuOpened(2, GameText.of("Farming ➜ Wheat"), 36));
        game.accept(new Facts.MenuContents(2, List.of(new SlotItem(10, "minecraft:paper", null, 1,
                GameText.of("Create Buy Order"), List.of(GameText.of("- 5.1 coins each | 64x from 1 offer"))))));
    }

    private float height() {
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        return panels.update(new MenuContents(menu, List.of()), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer())).height();
    }

    private List<TooltipLine> tips() {
        var item = ItemReader.read(ItemReader.parseJson("{\"id\":\"WHEAT\"}"), "Wheat", List.of(), 1).orElseThrow();
        return game.services().tooltips().lines(item, true);
    }

    private void cleared() {
        assertTrue(values.get(PRICE_AGE).isEmpty());
        assertTrue(values.get(REFRESH_IN).isEmpty());
        assertTrue(values.get(PRODUCT).isEmpty());
        assertTrue(values.get(CHANGE).isEmpty());
        assertTrue(values.get(SPREAD).isEmpty());
        assertTrue(values.get(BUY_DEPTH).isEmpty());
        assertTrue(values.get(SELL_DEPTH).isEmpty());
        assertEquals(0, height());
    }

    @Test void secondsReuseTheChartUntilThePriceEvent() {
        game.prices().bazaarRefresh(new Refresh(now.plusSeconds(100), false, false));
        open();
        float chart = height();
        game.prices().bazaarHistory("WHEAT", DAY, List.of());
        now = now.plusSeconds(1);
        game.ticks(20);
        assertEquals(99L, values.get(REFRESH_IN).orElseThrow());
        assertEquals(chart, height());
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertTrue(height() < chart);
    }

    @Test void countdownSurvivesWarpAndRestartsOnDownload() {
        game.prices().bazaarUpdated(BOOK.fetched()).bazaarRefresh(new Refresh(now.plusSeconds(60), false, false));
        open();
        float full = height();
        assertEquals(4L, values.get(PRICE_AGE).orElseThrow());
        assertEquals(60L, values.get(REFRESH_IN).orElseThrow());
        now = now.plusSeconds(1);
        game.ticks(20);
        assertEquals(59L, values.get(REFRESH_IN).orElseThrow());
        game.accept(new Facts.MenuClosed(2));
        cleared();
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "garden", null));
        open();
        assertEquals(59L, values.get(REFRESH_IN).orElseThrow());
        settings.set(REFRESH, false);
        assertTrue(height() < full);
        settings.set(PANEL, false);
        now = now.plusSeconds(59);
        game.prices().bazaarRefresh(new Refresh(now, true, false));
        game.ticks(20);
        assertTrue(values.get(REFRESH_IN).isEmpty());
        assertEquals(5L, values.get(PRICE_AGE).orElseThrow());
        game.prices().bazaarRefresh(new Refresh(now.plusSeconds(300), false, true));
        game.ticks(20);
        assertEquals(300L, values.get(REFRESH_IN).orElseThrow());
        now = now.plusSeconds(300);
        game.prices().bazaarUpdated(now).bazaarRefresh(new Refresh(now.plusSeconds(300), false, false))
                .bazaarBook("WHEAT", new BazaarBook(
                        BOOK.buyOrders(), BOOK.sellOffers(), 0, 5100, now));
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(0L, values.get(PRICE_AGE).orElseThrow());
        assertEquals(300L, values.get(REFRESH_IN).orElseThrow());
        assertEquals(0, height());
        game.accept(new Facts.MenuClosed(2));
        cleared();
    }

    @Test void lifecycleAndScope() {
        open();
        assertTrue(height() > 0);
        assertEquals("WHEAT", values.get(PRODUCT).orElseThrow());
        assertEquals(10, values.get(CHANGE).orElseThrow());
        assertEquals(20, values.get(SPREAD).orElseThrow());
        assertEquals(30L, values.get(BUY_DEPTH).orElseThrow());
        assertEquals(60L, values.get(SELL_DEPTH).orElseThrow());
        assertTrue(tips().isEmpty());
        game.accept(new Facts.MenuClosed(2));
        cleared();
        game.accept(new Facts.MenuOpened(3, GameText.of("Chest"), 54));
        cleared();
        game.accept(new Facts.MenuClosed(3));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "garden", null));
        open();
        assertTrue(height() > 0);
        settings.set(Setting.toggle("items.bazaar_graph.enabled", true), false);
        game.kernel().features().refresh();
        cleared();
        game.accept(new Facts.MenuClosed(2));
        assertTrue(tips().isEmpty());
    }

    @Test void settingsAndUnknownValues() {
        open();
        float full = height();
        settings.set(DEPTH_ROWS, 0L);
        float prices = height();
        assertTrue(prices < full);
        settings.set(HISTORY, false);
        assertTrue(height() < prices);
        assertEquals(10, values.get(CHANGE).orElseThrow());
        settings.set(WINDOW, "6h");
        assertTrue(values.get(CHANGE).isEmpty());
        settings.set(WINDOW, "24h");
        settings.set(SERIES, "buy");
        assertEquals(0, values.get(CHANGE).orElseThrow());
        settings.set(PANEL, false);
        assertEquals(0, height());
        assertTrue(values.get(PRODUCT).isPresent());
        game.accept(new Facts.MenuClosed(2));
        game.accept(new Facts.MenuOpened(3, GameText.of("Farming ➜ Carrot"), 36));
        cleared();
    }

    @Test void detailOnlyMemoAndRefresh() {
        var lines = tips();
        assertEquals(1, lines.size());
        assertTrue(lines.getFirst().detail());
        assertEquals("Bazaar 24h +10% · low 8 · high 11", lines.getFirst().text());
        game.prices().bazaarHistory("WHEAT", DAY, POINTS.subList(0, 2));
        assertEquals(lines, tips());
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertTrue(tips().isEmpty());
        game.prices().bazaarHistory("WHEAT", DAY, POINTS);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(lines, tips());
        settings.set(TOOLTIP, false);
        assertTrue(tips().isEmpty());
    }
}
