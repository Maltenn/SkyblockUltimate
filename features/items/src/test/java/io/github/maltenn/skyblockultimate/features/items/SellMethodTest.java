package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SellMethodTest {
    @TempDir
    Path folder;
    private ReplayHarness harness;
    private Settings settings;

    @BeforeEach
    void start() {
        harness = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.EPOCH),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = harness.kernel().services().get(Settings.class);
        settings.set(Setting.toggle("items.sell_method.enabled", false), true);
        // Its own panel is what these tests measure: the pin line of a product page is another feature's.
        settings.set(Setting.toggle("items.bazaar_pins.enabled", true), false);
        harness.prices().bazaar("GEM", 120, 100).npc("GEM", 90);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
    }

    private static SkyblockItem stack(String id, int count) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"" + id + "\"}"), "Gem", List.of(), count).orElseThrow();
    }

    private List<TooltipLine> lines(int count) {
        return harness.services().tooltips().lines(stack("GEM", count));
    }

    /** An Ironman cannot use the Bazaar, so 118 coins from a sell offer is no answer. */
    @Test
    void noAdviceWithoutABazaar() {
        harness.prices().valuation(io.github.maltenn.skyblockultimate.api.price.Valuation.NPC);
        assertTrue(lines(1).stream().noneMatch(line -> line.text().contains("Best sale")), lines(1).toString());
    }

    /** Three were bought all week: an offer at 120 may never fill, so the 98.8 of an instant sale is what counts. */
    @Test
    void anOfferNobodyBuysIsNoBestSale() {
        harness.prices().bazaarBook("GEM", new io.github.maltenn.skyblockultimate.api.price.BazaarBook(
                List.of(), List.of(), 900, 3, Instant.EPOCH));
        assertEquals("Best sale: Instant sell 98.8", lines(1).getLast().text());
        harness.prices().bazaarBook("GEM", new io.github.maltenn.skyblockultimate.api.price.BazaarBook(
                List.of(), List.of(), 900, 50, Instant.EPOCH));
        assertEquals("Best sale: Sell offer 118.5 (+19.8 vs instant)", lines(1).getLast().text());
        assertTrue(lines(64).getLast().text().startsWith("Best sale: Instant sell 6"), lines(64).toString());
    }

    @Test
    void offerFollowsRawPricesAndSharesStackSetting() {
        assertEquals(new TooltipLine("Best sale: Sell offer 118.5 (+19.8 vs instant)", TooltipLine.GREEN), lines(1).getLast());
        assertEquals(new TooltipLine("Best sale: Sell offer 474 (+79 vs instant)", TooltipLine.GREEN), lines(4).getLast());
        settings.set(PriceTooltips.STACK, false);
        assertEquals(lines(1), lines(4));
        settings.set(SellMethod.TOOLTIP, false);
        assertEquals(List.of("Bazaar: Buy 120 / Sell 100", "NPC sell: 90"),
                lines(4).stream().map(TooltipLine::text).toList());
    }

    @Test
    void comparesOnlyAltarPiecesOnMarketProfiles() {
        harness.prices().npc("ENDER_GAUNTLET", 5000).npc("OTHER", 5000).bazaar("ESSENCE_DRAGON", 5000, 4000);
        var tips = harness.services().tooltips();
        var piece = stack("ENDER_GAUNTLET", 1);
        assertEquals("Draconic Altar: " + Format.coins(11850) + " after tax vs NPC " + Format.coins(5000),
                tips.lines(piece).getLast().text());
        assertTrue(tips.lines(stack("OTHER", 1)).stream().noneMatch(line -> line.text().contains("Altar")));
        harness.prices().valuation(io.github.maltenn.skyblockultimate.api.price.Valuation.NPC);
        harness.kernel().events().post(new io.github.maltenn.skyblockultimate.api.price.PricesUpdated(
                io.github.maltenn.skyblockultimate.api.price.PricesUpdated.Source.VALUATION));
        assertTrue(tips.lines(piece).stream().noneMatch(line -> line.text().contains("Altar")));
    }

    @Test
    void instantNpcAndNpcOnly() {
        harness.prices().bazaar("GEM", 101, 100);
        assertEquals(new TooltipLine("Best sale: Instant sell 98.8", TooltipLine.GRAY), lines(1).getLast());
        harness.prices().npc("GEM", 110).npc("OTHER", 5);
        assertEquals(new TooltipLine("Best sale: NPC 440 (+41 vs Bazaar)", TooltipLine.GREEN), lines(4).getLast());
        var tips = harness.services().tooltips();
        var other = stack("OTHER", 4);
        assertEquals(1, tips.lines(other).size());
        settings.set(SellMethod.NPC_ONLY, true);
        assertEquals(new TooltipLine("Best sale: NPC 20", TooltipLine.GREEN), tips.lines(other).getLast());
    }

    private Size panel(String type, List<SkyblockItem> items) {
        Menu menu = new Menu(type, "Mining \u279c Gem", Optional.of("Gem"), 54, List.of());
        return harness.services().menuPanels().update(new MenuContents(Optional.of(menu), items),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
    }

    @Test
    void productSlotWinsOverNameAndValuesFollowCarriedAmountUntilClose() {
        harness.prices().name("OTHER", "Gem");
        var events = harness.kernel().events();
        events.post(new InventorySnapshot(Map.of(0, stack("GEM", 3), 12, stack("GEM", 1), 14, stack("OTHER", 20))));
        var items = List.of(stack("GEM", 64));
        assertEquals(Size.ZERO, panel("bazaar_category", items));
        assertTrue(panel("bazaar_item", items).height() > 0);
        var values = harness.session().values();
        assertEquals("sell_order", values.get(SellMethod.BEST).orElseThrow());
        assertEquals(79L, values.get(SellMethod.GAIN).orElseThrow());
        assertEquals(4L, values.get(SellMethod.AMOUNT).orElseThrow());
        events.post(new InventorySnapshot(Map.of()));
        assertEquals(0L, values.get(SellMethod.AMOUNT).orElseThrow());
        assertEquals(20L, values.get(SellMethod.GAIN).orElseThrow());
        events.post(new MenuChanged(Optional.empty(), Optional.empty()));
        assertTrue(values.get(SellMethod.BEST).isEmpty());
        assertTrue(values.get(SellMethod.GAIN).isEmpty());
        assertTrue(values.get(SellMethod.AMOUNT).isEmpty());
    }

    @Test
    void menuEventsPublishWithoutDrawingAndClearWhenNavigatingAway() {
        var slot = new MenuItem(13, "minecraft:diamond", Optional.of("GEM"), 1, "Gem", List.of());
        var page = new Menu("bazaar_item", "Mining \u279c Gem", Optional.of("Gem"), 54, List.of(slot));
        var category = new Menu("bazaar_category", "Mining", Optional.empty(), 54, List.of());
        var events = harness.kernel().events();
        var values = harness.session().values();
        events.post(new MenuChanged(Optional.of(page), Optional.empty()));
        assertEquals("sell_order", values.get(SellMethod.BEST).orElseThrow());
        settings.set(SellMethod.TAX_PERCENT, 300L);
        events.post(new InventorySnapshot(Map.of(3, stack("GEM", 10))));
        assertEquals(194L, values.get(SellMethod.GAIN).orElseThrow());
        events.post(new MenuChanged(Optional.of(category), Optional.of(page)));
        assertTrue(values.get(SellMethod.BEST).isEmpty());
        assertTrue(values.get(SellMethod.GAIN).isEmpty());
        assertTrue(values.get(SellMethod.AMOUNT).isEmpty());
    }

    @Test
    void nameFallbackShowsEachAndHiddenPanelStillPublishes() {
        harness.prices().name("GEM", "Gem");
        assertTrue(panel("bazaar_item", List.of()).width() > 0);
        settings.set(SellMethod.PANEL, false);
        settings.set(SellMethod.MIN_GAIN_PERCENT, 25L);
        assertEquals(Size.ZERO, panel("bazaar_item", List.of(stack("GEM", 1))));
        assertEquals("insta_sell", harness.session().values().get(SellMethod.BEST).orElseThrow());
    }
}
