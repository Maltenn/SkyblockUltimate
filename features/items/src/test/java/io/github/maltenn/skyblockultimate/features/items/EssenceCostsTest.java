package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.item.CatalogItemUpgrades;
import io.github.maltenn.skyblockultimate.core.item.ItemCatalog;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EssenceCostsTest {
    @TempDir Path folder;
    private ReplayHarness harness;
    private ItemUpgrades upgrades;
    private FixedPrices prices;
    private Values values;

    private void start(boolean register) throws Exception {
        harness = ReplayHarness.withServices(folder, InstantSource.system(),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        if (register) {
            try (var in = getClass().getResourceAsStream("/upgrades.json")) {
                var catalog = ItemCatalog.parse(in.readAllBytes());
                upgrades = new CatalogItemUpgrades(() -> catalog);
                harness.kernel().services().register(ItemUpgrades.class, upgrades);
            }
        }
        prices = harness.prices().bazaar("ESSENCE_WITHER", 2000, 1000)
                .bazaar("ESSENCE_CRIMSON", 100, 50).lowestBin("HYPERION", 100_000_000);
        values = harness.kernel().services().get(Values.class);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
    }

    private static SkyblockItem item(String id, int stars, String... lore) {
        return ItemReader.read(Map.of("id", id, "upgrade_level", stars), id, List.of(lore), 1).orElseThrow();
    }

    private List<String> lines(SkyblockItem item) {
        return harness.services().tooltips().lines(item).stream().map(TooltipLine::text).toList();
    }

    @Test
    void investedStarsAndMenu() throws Exception {
        start(true);
        var five = item("HYPERION", 5, "LEGENDARY DUNGEON SWORD");
        var seven = item("HYPERION", 7, "LEGENDARY DUNGEON SWORD");
        assertTrue(lines(five).stream().anyMatch(s -> s.contains("Next star: 1 First Master Star")));
        assertTrue(lines(seven).stream().anyMatch(s -> s.contains("Next star: 1 Third Master Star")));
        assertEquals(6_700_000, EssenceCosts.invested(five, upgrades, prices).coins());
        prices.lowestBin("FIRST_MASTER_STAR", 4_050_000);
        assertTrue(lines(seven).stream().anyMatch(s -> s.startsWith("Est. value: ") && s.endsWith("+")), lines(seven).toString());
        assertTrue(lines(seven).stream().noneMatch(s -> s.startsWith("Stars ")), "the value has them");
        prices.lowestBin("SECOND_MASTER_STAR", 5_000_000);
        var stars = EssenceCosts.invested(seven, upgrades, prices);
        assertFalse(stars.unknown());
        double worth = 100_000_000 + 6_700_000 * .7 + 9_050_000 * .9;
        assertEquals(worth, ItemValue.estimate(seven, prices, upgrades).orElseThrow(), 1e-3);
        assertEquals(worth, MenuValue.lines(List.of(seven), prices, upgrades).getFirst().value(), 1e-3);
        harness.kernel().services().get(Settings.class).set(ItemValue.STARS, false);
        assertFalse(lines(seven).stream().anyMatch(s -> s.contains("stars 4.7M")));
    }

    @Test
    void previousStarsPrestigeAndMaterials() throws Exception {
        start(true);
        prices.lowestBin("HEAVY_PEARL", 10).lowestBin("KUUDRA_TEETH", 20);
        var hot = item("HOT_CRIMSON_CHESTPLATE", 3);
        assertEquals((555 + 150 + 575) * 100 + 9 * 10 + 10 * 20, EssenceCosts.invested(hot, upgrades, prices).coins());
        assertTrue(lines(item("CRIMSON_CHESTPLATE", 10)).stream()
                .anyMatch(s -> s.startsWith("Prestige: 150 Crimson + 10 Kuudra Teeth")));
        var wand = item("FIRE_VEIL_WAND", 1);
        assertTrue(EssenceCosts.invested(wand, upgrades, prices).unknown());
        prices.bazaar("LUMINO_FIBER", 40, 30).bazaar("SPELL_POWDER", 90, 80);
        assertEquals(20170, EssenceCosts.invested(wand, upgrades, prices).coins());
        assertTrue(lines(wand).stream().anyMatch(s -> s.contains("500 Crimson + 4 Lumino Fiber + 2 Spell Powder")));
    }

    /** The panels mark what the total leaves out, as the tooltip does, and nothing else. */
    @Test
    void panelsMarkOnlyWhatTheirTotalLeavesOut() throws Exception {
        start(true);
        var enchanted = ItemReader.read(Map.of("id", "HYPERION", "enchantments", Map.of("smite", 7)), "Hyperion",
                List.of(), 1).orElseThrow();
        assertTrue(ItemEstimate.of(enchanted, prices, upgrades).orElseThrow().partial());
        assertTrue(MenuValue.lines(List.of(enchanted), prices, upgrades).getFirst().unknown());
        var menu = TradeSlotsTest.menu(TradeSlotsTest.slot(0, "HYPERION", "Hyperion"));
        assertTrue(TradeQuote.of(menu, List.of(enchanted), prices, upgrades).you().uncertain());

        // Heavy Pearl and Kuudra Teeth went into the tier before, which the price of this tier holds already.
        prices.lowestBin("HOT_CRIMSON_CHESTPLATE", 1_000_000);
        var hot = item("HOT_CRIMSON_CHESTPLATE", 3);
        assertTrue(EssenceCosts.invested(hot, upgrades, prices).unknown());
        assertFalse(ItemEstimate.of(hot, prices, upgrades).orElseThrow().partial());
        assertFalse(MenuValue.lines(List.of(hot), prices, upgrades).getFirst().unknown());
        var trade = TradeSlotsTest.menu(TradeSlotsTest.slot(0, "HOT_CRIMSON_CHESTPLATE", "Hot"));
        assertFalse(TradeQuote.of(trade, List.of(hot), prices, upgrades).you().uncertain());
    }

    @Test
    void nextRemainingAndAnyLore() throws Exception {
        start(true);
        var sword = item("HYPERION", 3, "LEGENDARY DUNGEON SWORD");
        assertTrue(lines(sword).contains("Next star: 900 Wither \u00b7 1.8M"));
        // Missing upgrades says the rest, unless it is off.
        assertTrue(lines(sword).stream().noneMatch(s -> s.startsWith("To max stars")), lines(sword).toString());
        var shift = harness.services().tooltips().lines(sword, true).stream().map(TooltipLine::text).toList();
        assertTrue(shift.contains("  2 stars, 2,400 Wither \u00b7 4.8M"), shift.toString());
        var settings = harness.kernel().services().get(Settings.class);
        var audit = io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("items.upgrade_audit.enabled", true);
        settings.set(audit, false);
        assertTrue(lines(sword).contains("To max stars: 2,400 Wither \u00b7 4.8M"));
        settings.set(audit, true);
        // Nobody can buy it there.
        prices.valuation(Valuation.NPC);
        assertTrue(lines(sword).contains("Next star: 900 Wither"), lines(sword).toString());
        prices.valuation(Valuation.MARKET);
        prices.bazaar("ESSENCE_MOON", 2000, 2);
        assertTrue(lines(item("X", 0, "Cost", "1,500 Moon Essence")).contains("Essence cost: 1,500 Moon \u00b7 3M"));
        assertTrue(lines(item("X", 0, "Cost: 12 Unknown Essence")).contains("Essence cost: 12 Unknown \u00b7 no price"));
        harness.kernel().services().get(Settings.class).set(Essence.SHIFT, true);
        var tips = harness.services().tooltips();
        assertTrue(tips.iconLines(List.of("Cost: 12 Moon Essence"), false).isEmpty());
        assertEquals("Essence cost: 12 Moon \u00b7 24k",
                tips.iconLines(List.of("Cost: 12 Moon Essence"), true).getFirst().text());
        assertFalse(lines(sword).stream().anyMatch(s -> s.startsWith("Next ")));
    }

    private static SlotItem slot(int index, String name, String... lore) {
        return new SlotItem(index, "minecraft:stone", null, 1, GameText.of(name),
                Arrays.stream(lore).map(GameText::of).toList());
    }

    private void shop(String balance) {
        harness.accept(new Facts.MenuContents(1, List.of(slot(0, "Header", "Your Wither Essence: " + balance),
                slot(1, "Dear", "Cost", "1,500 Wither Essence"), slot(2, "Cheap", "Cost: 900 Wither Essence"),
                slot(3, "Done", "Cost", "10 Wither Essence", "MAXED OUT!"),
                slot(4, "Bought", "UNLOCKED", "Cost: 20 Wither Essence"))));
    }

    @Test
    void shopAndWidgetLifecycle() throws Exception {
        start(true);
        List<Map<String, Object>> events = new ArrayList<>();
        harness.kernel().services().get(Triggers.class).listen(Essence.ENOUGH, events::add);
        var open = new Facts.MenuOpened(1, GameText.of("Wither Essence Shop"), 54);
        harness.accept(open);
        shop("2,275");
        var state = harness.kernel().services().get(SkyblockState.class);
        var shop = EssenceShop.read(state, state.menu().orElseThrow()).orElseThrow();
        assertEquals(List.of("Cheap", "Dear"), shop.perks().stream().map(EssenceShop.Perk::name).toList());
        var panels = harness.services().menuPanels();
        var size = panels.update(new MenuContents(state.menu(), List.of()), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        assertTrue(size.height() > 0);
        assertFalse(panels.drawList().isEmpty());
        assertEquals(125L, values.get(Essence.SHORT).orElseThrow());
        assertEquals(250000.0, values.get(Essence.COST).orElseThrow());
        assertTrue(events.isEmpty());
        harness.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                List.of(GameText.of("Info"), GameText.of("Essence:"), GameText.of(" Wither: 1,234"))));
        assertEquals(1234L, values.get(Essence.BALANCES).orElseThrow().get("WITHER"));
        var sword = item("HYPERION", 3);
        assertTrue(harness.services().tooltips().lines(sword)
                .contains(new TooltipLine("You have 1,234 Wither (enough)", TooltipLine.GREEN).asDetail()));
        harness.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"))));
        shop("2,400");
        shop("2,500");
        assertEquals(List.of(Map.of("type", "WITHER", "owned", 2400L, "needed", 2400L)), events);
        assertEquals(0L, values.get(Essence.SHORT).orElseThrow());
        harness.accept(new Facts.MenuClosed(1));
        assertTrue(values.get(Essence.COST).isEmpty());
        assertTrue(harness.services().tooltips().lines(sword)
                .contains(new TooltipLine("You have 2,500 Wither (enough)", TooltipLine.GREEN).asDetail()));
        harness.accept(open);
        shop("3,000");
        assertEquals(2, events.size());
        harness.kernel().events().post(new ProfileChanged(Optional.of("Apple"), "Pear"));
        assertTrue(values.get(Essence.BALANCES).orElseThrow().isEmpty());
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }

    private EssenceShop open(String title, SlotItem... slots) {
        harness.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        harness.accept(new Facts.MenuContents(1, List.of(slots)));
        var state = harness.kernel().services().get(SkyblockState.class);
        return EssenceShop.read(state, state.menu().orElseThrow()).orElseThrow();
    }

    @Test
    void everyPerkTierHasACost() {
        var table = EssencePerks.load();
        assertEquals(0, table.skipped());
        assertEquals(11, table.shops().size());
        assertEquals(List.of(100L, 250L, 500L, 1000L, 1500L), table.tiers("WITHER", "Forbidden Health"));
        assertTrue(table.tiers("WITHER", "Boss Luck").isEmpty());
        assertEquals(3, EssencePerks.parse(List.of("A\tB", "A\tB\tx", "A\tB\t0", "A\tB\t5")).skipped());
    }

    @Test
    void sumsEveryTierLeft() throws Exception {
        start(true);
        prices.bazaar("ESSENCE_SPIDER", 100, 80);
        var shop = open("Spider Essence Shop", slot(4, "Spider Essence Shop", "Your Spider Essence: 7,000"),
                slot(10, "Spider Training II", "Cost", "1,250 Spider Essence"),
                slot(11, "Bane V", "Cost", "5,000 Spider Essence"),
                slot(12, "Toxophilite V", "UNLOCKED"), slot(13, "Vermin Control V", "UNLOCKED"),
                slot(14, "Empowered Agility X", "UNLOCKED"));
        assertFalse(shop.partial());
        assertEquals(6_250, shop.needed());
        assertEquals(11_250, shop.all());
        assertEquals(0L, values.get(Essence.SHORT).orElseThrow());
        assertEquals(4_250L, values.get(Essence.ALL_SHORT).orElseThrow());
        assertEquals(425_000.0, values.get(Essence.ALL_COST).orElseThrow());
        var tips = harness.services().tooltips();
        assertEquals(List.of("Essence cost: 1,250 Spider \u00b7 125k", "To max (2 levels): 6,250 \u00b7 625k", "Enough essence"),
                tips.iconLines(List.of("Cost", "1,250 Spider Essence"), false).stream().map(TooltipLine::text).toList());
        assertEquals(1, tips.iconLines(List.of("Cost", "5,000 Spider Essence"), false).size());

        Map<Element, PanelPart> parts = new java.util.IdentityHashMap<>();
        shop.panel(7_000L, prices, 6, true, true, parts);
        var clicks = parts.values().stream().flatMap(part -> part.click().stream()).toList();
        assertEquals(2, clicks.size());
        assertEquals("bz Spider Essence", clicks.getFirst().command());
        shop.panel(7_000L, prices, 6, false, true, parts);
        assertTrue(parts.values().stream().allMatch(part -> part.click().isEmpty()));
        shop.panel(7_000L, prices, 6, true, false, parts);
        assertTrue(parts.isEmpty(), "all next tiers are covered");

        // Profiles without the Bazaar see essence only.
        prices.valuation(Valuation.NPC);
        assertEquals("To max (2 levels): 6,250", tips.iconLines(List.of("Cost", "1,250 Spider Essence"), false).get(1).text());
    }

    @Test
    void changedOrUnseenPerksOnlyRaiseTheLowerLimit() throws Exception {
        start(true);
        var changed = open("Spider Essence Shop", slot(10, "Spider Training II", "Cost", "2,000 Spider Essence"),
                slot(11, "Brand New Perk I", "Cost", "10 Spider Essence"));
        assertTrue(changed.partial());
        assertEquals(2_010, changed.all());
        var unseen = open("Spider Essence Shop", slot(10, "Spider Training II", "Cost", "1,250 Spider Essence"));
        assertTrue(unseen.partial());
        assertEquals(6_250, unseen.all());
        var single = open("Forest Essence Shop", slot(10, "Axed", "Cost", "5,000 Forest Essence"));
        assertTrue(single.perks().getFirst().known());
    }

    @Test
    void offersTheMissingAmountInTheBazaarSign() throws Exception {
        start(true);
        prices.name("ESSENCE_WITHER", "Wither Essence");
        harness.accept(new Facts.MenuOpened(1, GameText.of("Wither Essence Shop"), 54));
        shop("2,275");
        harness.accept(new Facts.MenuClosed(1));
        var product = new io.github.maltenn.skyblockultimate.api.skyblock.Menu("bazaar_item", "Combat ➜ Wither Essence",
                Optional.of("Wither Essence"), 54, List.of());
        var amount = new io.github.maltenn.skyblockultimate.api.skyblock.Menu("unknown", "How many do you want?",
                Optional.empty(), 54, List.of());
        var sign = values.get(ShoppingListSign.ESSENCE).orElseThrow();
        sign.menu(product, prices);
        sign.menu(amount, prices);
        assertEquals("125", sign.suggest(List.of()).orElseThrow().text());
        harness.kernel().services().get(Settings.class).set(Essence.SIGN, false);
        assertTrue(values.get(ShoppingListSign.ESSENCE).isEmpty());
    }

    private static final io.github.maltenn.skyblockultimate.api.skyblock.Menu PRODUCT =
            new io.github.maltenn.skyblockultimate.api.skyblock.Menu("bazaar_item", "Combat ➜ Wither Essence",
                    Optional.of("Wither Essence"), 54, List.of());
    private static final io.github.maltenn.skyblockultimate.api.skyblock.Menu AMOUNT =
            new io.github.maltenn.skyblockultimate.api.skyblock.Menu("unknown", "How many do you want?",
                    Optional.empty(), 54, List.of());

    private String offered() {
        var sign = values.get(ShoppingListSign.ESSENCE).orElse(null);
        if (sign == null) return "";
        sign.menu(PRODUCT, prices);
        sign.menu(AMOUNT, prices);
        return sign.suggest(List.of()).map(s -> s.text()).orElse("");
    }

    @Test
    void theMissingAmountSurvivesTheWarpToTheBazaar() throws Exception {
        start(true);
        prices.name("ESSENCE_WITHER", "Wither Essence");
        String id = "00000000-0000-0000-0000-000000000001";
        harness.warp("mini1A", "dungeon_hub", "Apple", id);
        harness.accept(new Facts.MenuOpened(1, GameText.of("Wither Essence Shop"), 54));
        shop("2,275");
        harness.accept(new Facts.MenuClosed(1));
        harness.warp("mini2B", "hub", "Apple", id);
        assertEquals("125", offered());
        // Some of it bought already.
        harness.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                List.of(GameText.of("Info"), GameText.of("Essence:"), GameText.of(" Wither: 2,300"))));
        assertEquals("100", offered());
        harness.warp("mini3C", "hub", "Pear", "00000000-0000-0000-0000-000000000002");
        assertEquals("", offered());
    }

    @Test
    void nothingIsOfferedOnceEveryPerkIsBought() throws Exception {
        start(true);
        prices.name("ESSENCE_WITHER", "Wither Essence");
        harness.accept(new Facts.MenuOpened(1, GameText.of("Wither Essence Shop"), 54));
        shop("2,275");
        assertEquals("125", offered());
        harness.accept(new Facts.MenuContents(1, List.of(slot(0, "Header", "Your Wither Essence: 5"),
                slot(3, "Done", "Cost", "10 Wither Essence", "MAXED OUT!"))));
        assertEquals("", offered());
    }

    @Test
    void absentService() throws Exception {
        start(false);
        assertFalse(lines(item("HYPERION", 3, "Cost: 1 Wither Essence")).stream()
                .anyMatch(s -> s.startsWith("Stars ") || s.startsWith("Essence cost")));
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }
}
