package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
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
        assertTrue(lines(five).stream().anyMatch(s -> s.contains("Next \u2605: 1 First Master Star")));
        assertTrue(lines(seven).stream().anyMatch(s -> s.contains("Next \u2605: 1 Third Master Star")));
        assertEquals(6_700_000, EssenceCosts.invested(five, upgrades, prices).coins());
        prices.lowestBin("FIRST_MASTER_STAR", 4_050_000);
        assertTrue(lines(seven).stream().anyMatch(s -> s.startsWith("Est. value: ") && s.endsWith("+")), lines(seven).toString());
        assertTrue(lines(seven).stream().anyMatch(s -> s.startsWith("Stars ") && s.contains("?")));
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

    @Test
    void nextRemainingAndAnyLore() throws Exception {
        start(true);
        var sword = item("HYPERION", 3);
        assertTrue(lines(sword).contains("Next \u2605: 900 Wither \u00b7 1.8M"));
        assertTrue(lines(sword).contains("To max: 2,400 Wither \u00b7 4.8M"));
        assertTrue(lines(item("HYPERION", 5)).contains("Max stars"));
        prices.bazaar("ESSENCE_MOON", 2000, 2);
        assertTrue(lines(item("X", 0, "Cost", "1,500 Moon Essence")).contains("Essence cost: 1,500 Moon \u00b7 3M"));
        assertTrue(lines(item("X", 0, "Cost: 12 Unknown Essence")).contains("Essence cost: 12 Unknown \u00b7 ?"));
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
                .contains(new TooltipLine("You have 1,234 Wither (need 1,166 more)", TooltipLine.RED).asDetail()));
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

    @Test
    void absentService() throws Exception {
        start(false);
        assertFalse(lines(item("HYPERION", 3, "Cost: 1 Wither Essence")).stream()
                .anyMatch(s -> s.startsWith("Stars ") || s.startsWith("Essence cost")));
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }
}
