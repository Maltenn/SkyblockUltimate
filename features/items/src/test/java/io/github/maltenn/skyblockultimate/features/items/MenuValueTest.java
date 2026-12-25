package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.core.item.ItemSearch;
import io.github.maltenn.skyblockultimate.core.item.MenuPanelRegistry;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Menu value panel and the search query, through the real wiring. */
class MenuValueTest {
    @TempDir
    Path folder;

    private ReplayHarness harness;
    private Prices prices;

    @BeforeEach
    void start() {
        List<ModuleDescriptor> modules = new GeneratedModule().modules();
        harness = ReplayHarness.withServices(folder, (InstantSource) () -> Instant.parse("2026-12-14T12:00:00Z"),
                modules.toArray(ModuleDescriptor[]::new));
        harness.prices().bazaar("ENCHANTED_DIAMOND", 170.5, 160)
                .lowestBin("HYPERION", 950_000_000)
                .npc("ENCHANTED_DIAMOND", 128);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        prices = harness.kernel().services().get(Prices.class);
    }

    private static SkyblockItem item(String id, String name, int count, String... lore) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"" + id + "\"}"), name, List.of(lore), count).orElseThrow();
    }

    @Test
    void petsDrawAsThemselves() {
        harness.prices().lowestBin("GUARDIAN;0", 20_000_000).lowestBin("SQUID;0", 1_000_000);
        var guardian = GeorgeOfferTest.pet("GUARDIAN", ",\"skin\":\"WATCHER\"");
        var squid = GeorgeOfferTest.pet("SQUID", "");
        assertEquals(List.of("PET:GUARDIAN:WATCHER", "PET:SQUID"),
                MenuValue.lines(List.of(squid, guardian), prices).stream().map(MenuValue.Line::icon).toList());
        assertEquals("HYPERION", item("HYPERION", "Hyperion", 1).iconId());
    }

    @Test
    void labelsKeepTheWholeName() {
        assertEquals("Enchanted Diamond", MenuValue.label(new MenuValue.Line("", "Enchanted Diamond", 1, 1, false)));
        assertEquals("Heroic Aspect of the Void \u00D76",
                MenuValue.label(new MenuValue.Line("", "Heroic Aspect of the Void", 6, 1, false)));
        assertEquals("Hyperion \u00D72", MenuValue.label(new MenuValue.Line("", "Hyperion", 2, 1, false)));
    }

    private static Optional<Menu> menu(String title) {
        return Optional.of(new Menu(Menu.UNKNOWN, title, Optional.empty(), 54, List.of()));
    }

    @Test
    void hopperCoinsCountInTheMinionMenu() {
        var hopper = new MenuItem(28, "minecraft:hopper", Optional.of("ENCHANTED_HOPPER"), 1, "Enchanted Hopper",
                List.of("Held Coins: 151,389"));
        var minion = new Menu("minion", "Snow Minion XI", Optional.of("Snow Minion"), 54, List.of(hopper));
        var settings = harness.kernel().services().get(Settings.class);
        settings.set(MenuValue.EVERY_MENU, true);
        MenuPanelRegistry panels = harness.services().menuPanels();
        settings.set(MinionHelper.HOPPER, false);
        for (int i = 0; i < 20; i++) panels.tick();
        panels.update(new MenuContents(Optional.of(minion), List.of()), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(220, 120);
        panels.drawList().replay(canvas);
        assertTrue(canvas.toString().contains("Hopper coins") && canvas.toString().contains("151.4k"), canvas.toString());
    }

    @Test
    void sameItemsMergeAndSortByValue() {
        List<SkyblockItem> items = List.of(item("ENCHANTED_DIAMOND", "Enchanted Diamond", 64),
                item("HYPERION", "Hyperion", 1, "LEGENDARY DUNGEON SWORD"),
                item("ENCHANTED_DIAMOND", "Enchanted Diamond", 10),
                item("STONE_PLACEHOLDER", "Nothing", 1));
        List<MenuValue.Line> lines = MenuValue.lines(items, prices);
        assertEquals(2, lines.size());
        assertEquals("HYPERION", lines.get(0).icon());
        assertEquals(74, lines.get(1).count());
        assertEquals(74 * 160, lines.get(1).value(), 0.001);
    }

    @Test
    void sacksCountWhatIsStored() {
        SkyblockItem sack = item("ENCHANTED_DIAMOND", "Enchanted Diamond", 1, "Stored: 1,200/20.1k", "Click to pickup!");
        assertEquals(1200, MenuValue.count(sack));
    }

    @Test
    void panelOnlyOnStorageMenus() {
        MenuPanelRegistry panels = harness.services().menuPanels();
        ElementLayout layout = new ElementLayout(new FixedWidthMeasurer());
        List<SkyblockItem> items = List.of(item("HYPERION", "Hyperion", 1));
        Size chest = panels.update(new MenuContents(menu("Large Chest"), items), Themes.MODERN, layout);
        assertTrue(chest.width() > 0 && chest.height() > 0);
        assertFalse(panels.drawList().isEmpty());
        assertEquals(Size.ZERO, panels.update(new MenuContents(menu("SkyBlock Menu"), items), Themes.MODERN, layout));
        assertEquals(Size.ZERO, panels.update(new MenuContents(menu("Ender Chest (1/9)"), List.of()), Themes.MODERN, layout));
        harness.kernel().services().get(Settings.class).set(MenuValue.EVERY_MENU, true);
        panels.tick();
        for (int i = 0; i < 20; i++) {
            panels.tick();
        }
        assertTrue(panels.update(new MenuContents(menu("SkyBlock Menu"), items), Themes.MODERN, layout).height() > 0);
        assertTrue(MenuValue.isStorage(menu("Jumbo Backpack (Slot #3)")));
        assertTrue(MenuValue.isStorage(menu("Enchanted Agronomy Sack")));
    }

    @Test
    void rewardChestsHaveOneTotal() {
        MenuPanelRegistry panels = harness.services().menuPanels();
        ElementLayout layout = new ElementLayout(new FixedWidthMeasurer());
        var settings = harness.kernel().services().get(Settings.class);
        var button = new MenuItem(31, "minecraft:chest", Optional.empty(), 1, "Open Reward Chest", List.of());
        List<SkyblockItem> items = List.of(item("HYPERION", "Hyperion", 1));
        for (String title : List.of("Gold Chest", "Bedrock", "Paid Chest", "Free Chest Chest")) {
            boolean kuudra = title.contains("Paid") || title.contains("Free");
            var panel = Setting.toggle(kuudra ? "combat.kuudra_profit.panel" : "dungeons.chest_profit.panel", true);
            var reward = new MenuContents(Optional.of(
                    new Menu(Menu.UNKNOWN, title, Optional.empty(), 54, List.of(button))), items);
            for (boolean every : List.of(false, true)) {
                settings.set(MenuValue.EVERY_MENU, every);
                assertEquals(Size.ZERO, fresh(panels, reward, layout), title);
            }
            settings.set(MenuValue.EVERY_MENU, false);
            if (title.endsWith("Chest")) {
                settings.set(panel, false);
                assertTrue(fresh(panels, reward, layout).height() > 0, title + " without the profit panel");
                settings.set(panel, true);
                assertTrue(fresh(panels, new MenuContents(menu(title), items), layout).height() > 0,
                        title + " is a chest somebody named so");
            }
        }
    }

    private static Size fresh(MenuPanelRegistry panels, MenuContents contents, ElementLayout layout) {
        for (int i = 0; i < 21; i++) panels.tick();
        return panels.update(contents, Themes.MODERN, layout);
    }

    @Test
    void searchWordsExclusionsAndValue() {
        SkyblockItem hyperion = item("HYPERION", "Hyperion", 1, "Gear Score: 700", "LEGENDARY DUNGEON SWORD");
        SkyblockItem diamonds = item("ENCHANTED_DIAMOND", "Enchanted Diamond", 64, "RARE");
        assertTrue(ItemSearch.parse("legendary sword").matches(hyperion, prices::value));
        assertTrue(ItemSearch.parse("SWORD hyper").matches(hyperion, prices::value));
        assertFalse(ItemSearch.parse("sword -dungeon").matches(hyperion, prices::value));
        assertTrue(ItemSearch.parse(">500m").matches(hyperion, prices::value));
        assertFalse(ItemSearch.parse(">500m").matches(diamonds, prices::value));
        assertTrue(ItemSearch.parse("diamond >=10k").matches(diamonds, prices::value), "64 × 160 = 10,240");
        assertTrue(ItemSearch.parse("enchanted diamond").matches(diamonds, prices::value), "id words");
        assertTrue(ItemSearch.parse("  ").matches(diamonds, prices::value));
        assertTrue(ItemSearch.parse("glass").matchesPlain("§7Glass Pane", List.of()));
        assertFalse(ItemSearch.parse(">1").matchesPlain("Glass Pane", List.of()));
    }

    @Test
    void fullSackAmountsAreConsistent() {
        var full = "Stored: 60.5k/60.5k";
        assertEquals(60480, MenuValue.count(item("COAL", "Coal", 1, full)));
        assertEquals("100%", SlotText.sackFill(List.of(full)).orElseThrow().text().orElseThrow());
        assertEquals(60500, MenuValue.count(item("COAL", "Coal", 1, "Stored: 60,500/60.5k")));
        assertEquals(1, MenuValue.count(item("COAL", "Coal", 1, "Stored: 999999999999999B/20k")));
    }

    @Test
    void npcValuation() {
        harness.prices().valuation(Valuation.NPC);
        var items = List.of(item("ENCHANTED_DIAMOND", "Diamond", 3), item("HYPERION", "Hyperion", 1));
        var lines = MenuValue.lines(items, prices);
        assertEquals(1, lines.size());
        assertEquals(384, lines.getFirst().value());
        assertTrue(MenuValue.panel(new MenuContents(menu("Large Chest"), items), prices,
                harness.kernel().settings(), null).toString().contains("NPC"));
    }
}
