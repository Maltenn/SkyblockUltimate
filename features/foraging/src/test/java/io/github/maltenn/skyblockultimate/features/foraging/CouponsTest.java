package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static io.github.maltenn.skyblockultimate.features.foraging.CouponReadTest.*;
import static io.github.maltenn.skyblockultimate.features.foraging.Coupons.*;
import static org.junit.jupiter.api.Assertions.*;

class CouponsTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private final List<Map<String, Object>> events = new ArrayList<>();
    private final SkyblockItem treat = item("TREAT", "Giant Frog Treat", 1, "Cost", "60 Agatha's Coupon", "Click to buy!");
    private final MenuContents shop = menu("Agatha's Shop", treat);

    @BeforeEach void start(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(),
                m.dependsOn(), m.features().stream().filter(f -> f.id().equals(Id.of("foraging.coupons"))).toList()));
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, modules.toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        values = game.session().values();
        game.services().triggers().listen(Id.of("foraging.coupon_shop_read"), events::add);
        game.prices().bazaar("AGATHA_COUPON", 12000, 10000).bazaar("TREAT", 900000, 600000);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private String draw(MenuContents contents) {
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        panels.update(contents, Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(200, 80);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    private void inventory() {
        game.kernel().events().post(new InventorySnapshot(Map.of(0, item("AGATHA_COUPON", "Coupon", 40),
                1, item("AGATHA_COUPON", "Coupon", 5), 2, item("MIRIA_COUPON", "Other", 40))));
    }

    @Test void rowTipsAndBestMarkInBothShops() {
        for (String sister : List.of("Agatha", "Miria")) {
            var prize = item("TREAT", "Treat", 2, "Cost", sister + "'s Coupon x10", "50 Coins", "Click to buy!");
            var contents = menu(sister + "'s Shop", prize);
            draw(contents);
            var part = java.util.stream.IntStream.range(0, 150)
                    .mapToObj(y -> game.services().menuPanels().partAt(15, y)).flatMap(Optional::stream)
                    .findFirst().orElseThrow();
            assertTrue(part.click().isEmpty());
            assertEquals(List.of("Resale ×2 · 1,185,000", "Price · 10 coupons", "Coins · −50",
                    "Profit per purchase · 1,184,950", "Profit per coupon · 118,495"), part.tip().orElseThrow().lore());
            var slot = new io.github.maltenn.skyblockultimate.api.skyblock.MenuItem(10, "minecraft:paper",
                    Optional.of(prize.id()), 2, prize.name(), prize.lore());
            var marks = game.services().slotOverlays();
            assertTrue(marks.menuSlotDecoration(slot, contents.menu().orElseThrow()).orElseThrow().highlight().isPresent());
            settings.set(PANEL, false);
            assertFalse(draw(contents).contains("Coupons"));
            assertTrue(marks.menuSlotDecoration(slot, contents.menu().orElseThrow()).isPresent());
            settings.set(PANEL, true);
            draw(menu("Other", prize));
            assertTrue(marks.menuSlotDecoration(slot, contents.menu().orElseThrow()).isEmpty());
        }
    }

    @Test void aLossIsNeverMarked() {
        var prize = item("TREAT", "Treat", 1, "Cost", "Agatha's Coupon x10", "900,000 Coins", "Click to buy!");
        var contents = menu("Agatha's Shop", prize);
        var slot = new io.github.maltenn.skyblockultimate.api.skyblock.MenuItem(10, "minecraft:paper",
                Optional.of(prize.id()), 1, prize.name(), prize.lore());
        draw(contents);
        assertTrue(values.get(RATE).orElseThrow() < 0);
        var marks = game.services().slotOverlays();
        assertTrue(marks.menuSlotDecoration(slot, contents.menu().orElseThrow()).isEmpty());
        game.prices().bazaar("TREAT", 2000000, 1500000);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertTrue(marks.menuSlotDecoration(slot, contents.menu().orElseThrow()).isPresent());
    }

    @Test void refreshAndSettings() {
        assertTrue(draw(shop).contains("Sell coupons"));
        assertTrue(values.get(OWNED).isEmpty());
        assertTrue(values.get(AFFORDABLE).isEmpty());
        assertEquals(9875, values.get(RATE).orElseThrow());
        inventory();
        assertFalse(draw(shop).contains("need 15"));
        assertTrue(java.util.stream.IntStream.range(0, 150)
                .mapToObj(y -> game.services().menuPanels().partAt(15, y)).flatMap(Optional::stream)
                .flatMap(part -> part.tip().stream()).anyMatch(tip -> tip.lore().contains("Missing · 15 coupons")));
        try (var sacks = values.publish(SackStock.STOCK)) {
            for (boolean exact : List.of(false, true)) {
                sacks.set(new SackStock(List.of(new SackStock.Entry("Coupon", Optional.of("AGATHA_COUPON"), 75, exact, 1))));
                assertEquals(exact ? 120 : 45, values.get(OWNED).orElseThrow());
            }
            assertTrue(draw(shop).contains("×2"));
            assertEquals(1, values.get(AFFORDABLE).orElseThrow());
        }
        game.prices().bazaar("TREAT", 900000, 300000);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        String text = draw(shop);
        assertTrue(text.indexOf("Sell coupons") < text.indexOf("Giant Frog Treat"), text);
        settings.set(PRICE, "offer");
        text = draw(shop);
        assertTrue(text.indexOf("Giant Frog Treat") < text.indexOf("Sell coupons"), text);
        settings.set(Setting.wholeNumber("items.sell_method.tax_percent", 125, 0, 300), 0L);
        assertEquals(15000, values.get(RATE).orElseThrow());
        settings.set(BASELINE, false);
        assertFalse(draw(shop).contains("Sell coupons"));
        assertEquals(12000, values.get(SELL).orElseThrow());
        settings.set(PANEL, false);
        assertFalse(draw(shop).contains("Coupons"));
        assertEquals(1, events.size());
        assertEquals(Map.of("shop", "agatha", "best", "Giant Frog Treat", "rate", 9875d, "sell_rate", 9875d,
                "affordable", 0L), events.getFirst());
    }

    @Test void waitsForPriceAndClearsOnExit() {
        inventory();
        var other = menu("Miria's Shop", item("CLAW", "Claw", 1, "Cost", "Miria's Coupon x20", "Click to buy!"));
        assertFalse(draw(menu("Fear Mongerer", treat)).contains("Coupons"));
        assertFalse(draw(menu("Miria's Shop", treat)).contains("Coupons"));
        assertTrue(draw(other).contains("1 cannot be sold"));
        assertTrue(events.isEmpty());
        game.prices().lowestBin("CLAW", 34000);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        assertTrue(draw(other).contains("Auction House after fees"));
        assertEquals("miria", values.get(SHOP).orElseThrow());
        assertEquals(40, values.get(OWNED).orElseThrow());
        assertEquals(-1d, events.getFirst().get("sell_rate"));
        assertFalse(draw(menu("Other", treat)).contains("Coupons"));
        assertTrue(values.get(SHOP).isEmpty());
    }

    @Test void rowLimitKeepsMissingCostsAndValuationRefreshes() {
        var ring = item("RING", "Ring", 1, "Cost", "Agatha's Coupon x30", "Moonglade Talisman");
        var small = item("SMALL", "Small Frog Treat", 1, "Cost", "Agatha's Coupon x30", "Click to trade!");
        var contents = menu("Agatha's Shop", treat, small, ring);
        game.prices().npc("SMALL", 3000).lowestBin("RING", 900000);
        inventory();
        String text = draw(contents);
        assertTrue(text.contains("best you can afford"), text);
        assertTrue(text.contains("No price: Moonglade Talisman"), text);
        settings.set(ROWS, 1L);
        text = draw(contents);
        assertFalse(text.contains("Small Frog Treat"), text);
        assertTrue(text.contains("No price: Moonglade Talisman"), text);
        game.prices().valuation(Valuation.NPC);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
        text = draw(contents);
        assertTrue(text.contains("NPC values") && text.contains("Small Frog Treat"), text);
        assertFalse(text.contains("Sell coupons"), text);
        assertTrue(values.get(SELL).isEmpty());
        assertEquals(1, events.size());
    }

    @Test void warpWaitsForReopen() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Agatha's Shop"), 54));
        inventory();
        draw(shop);
        assertEquals(1, events.size());
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "foraging_3", null));
        assertTrue(values.get(BEST).isEmpty());
        assertFalse(draw(shop).contains("Coupons"));
        assertEquals(1, events.size());
        game.accept(new Facts.MenuClosed(1));
        game.accept(new Facts.MenuOpened(2, GameText.of("Agatha's Shop"), 54));
        assertTrue(draw(shop).contains("Coupons"));
        assertTrue(values.get(OWNED).isEmpty());
        assertEquals(2, events.size());
        game.accept(new Facts.MenuClosed(2));
        assertTrue(values.get(SHOP).isEmpty());
        assertTrue(values.get(RATE).isEmpty());
        assertTrue(values.get(SELL).isEmpty());
    }
}
