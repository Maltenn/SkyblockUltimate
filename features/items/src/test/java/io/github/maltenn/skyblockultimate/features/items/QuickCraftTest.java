package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.domain.menu.GuardMenus;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class QuickCraftTest {
    private ReplayHarness harness;
    private Settings settings;
    private final List<Map<String, Object>> events = new ArrayList<>();
    private final SkyblockItem expensive = ItemReader.read(Map.of("id", "HYPERION"), "Crafted Blade",
            List.of(), 1).orElseThrow();

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.parse("2026-12-14T12:00:00Z")),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.prices().lowestBin("HYPERION", 950_000_000).bazaar("DIAMOND", 10, 8);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        settings = harness.kernel().settings();
        assertTrue(craft(expensive).isEmpty(), "a dear result is no loss");
        settings.set(Setting.toggle("items.quick_craft.enabled", false), true);
        harness.kernel().features().refresh();
        harness.kernel().services().get(Triggers.class).listen(QuickCraftGuard.STOPPED, events::add);
    }

    private Optional<String> craft(SkyblockItem item) {
        return harness.services().itemGuard().check(item, Action.CRAFT);
    }

    private static SkyblockItem icon(String name, String rarity, int count) {
        return GuardMenus.iconItem(new GuardMenus.Icon(name, List.of(rarity, "Click to craft!")), count);
    }

    @Test
    void confirmationReversesOnlyTheValue() {
        var values = harness.session().values();
        String reason = "worth about 950M coins";
        assertEquals(Optional.of(reason), craft(expensive));
        assertEquals(950_000_000.0, values.get(QuickCraftGuard.KEPT).orElseThrow());
        assertTrue(craft(expensive).isEmpty());
        assertEquals(0.0, values.get(QuickCraftGuard.KEPT).orElseThrow());
        assertTrue(craft(expensive).isEmpty(), "the yes holds for the next one of the same");
        assertEquals(1L, values.get(QuickCraftGuard.BLOCKED).orElseThrow());
        assertEquals(expensive.name(), values.get(QuickCraftGuard.LAST).orElseThrow());
        assertEquals(List.of(Map.of("item", expensive.name(), "value", 950_000_000.0, "reason", reason)), events);
    }

    @Test
    void pricesKnownStacksAndLooksUpMissingIdsByName() {
        assertTrue(craft(ItemReader.read(Map.of("id", "DIAMOND"), "Diamond", List.of("RARE"), 64)
                .orElseThrow()).isEmpty());
        harness.prices().name("GEM", "Blue Gem").lowestBin("GEM", 50_000);
        assertTrue(craft(icon("Blue Gem", "LEGENDARY", 1)).isEmpty());
        assertEquals(Optional.of("worth about 100k coins"), craft(icon("Blue Gem", "COMMON", 2)));
        assertTrue(craft(expensive).isPresent());
        assertTrue(craft(expensive).isEmpty());
        assertEquals(100_000.0, harness.session().values().get(QuickCraftGuard.KEPT).orElseThrow());
        settings.set(QuickCraftGuard.MIN_VALUE, 100_001L);
        assertTrue(craft(icon("Blue Gem", "COMMON", 2)).isEmpty());
    }

    @Test
    void unknownPriceUsesRarityWhenAvailable() {
        var legendary = icon("Relic", "LEGENDARY", 4);
        var common = icon("Dust", "COMMON", 1);
        assertEquals(Optional.of("price unknown"), craft(legendary));
        assertEquals(-1.0, events.getFirst().get("value"));
        assertEquals(0.0, harness.session().values().get(QuickCraftGuard.KEPT).orElseThrow());
        assertTrue(craft(common).isEmpty());
        assertEquals(Optional.of("price unknown"), craft(icon("Mystery", "", 1)));
        settings.set(QuickCraftGuard.MIN_RARITY, "off");
        assertEquals(Optional.of("price unknown"), craft(common));
        settings.set(QuickCraftGuard.UNKNOWN, false);
        assertTrue(craft(legendary).isEmpty());
        assertTrue(craft(common).isEmpty());
        assertTrue(craft(common).isEmpty());
    }

    @Test
    void allowsIdsAndPlainNamesIgnoringCase() {
        settings.set(QuickCraftGuard.ALLOW, "diamond hyperion, Blue GEM");
        assertTrue(craft(expensive).isEmpty());
        assertTrue(craft(icon("Blue Gem", "RARE", 1)).isEmpty());
        settings.set(QuickCraftGuard.ALLOW, "crafted BLADE");
        assertTrue(craft(expensive).isEmpty());
        settings.set(QuickCraftGuard.ALLOW, "");
        assertTrue(craft(expensive).isPresent());
    }

    @Test
    void independentOfProtectionAndRemovedWhenDisabled() {
        var guard = harness.services().itemGuard();
        var unknown = icon("Mystery", "", 1);
        assertTrue(guard.check(unknown, Action.DROP).isEmpty());
        assertTrue(guard.check(unknown, Action.SELL).isEmpty());
        assertTrue(craft(unknown).isPresent());
        settings.set(Setting.toggle("items.quick_craft.enabled", false), false);
        harness.kernel().features().refresh();
        assertTrue(craft(expensive).isEmpty());
        assertTrue(harness.session().values().get(QuickCraftGuard.BLOCKED).isEmpty());
    }

    @Test
    void npcValuation() {
        harness.prices().valuation(Valuation.NPC);
        assertEquals(Optional.of("worth about 950M coins"), craft(expensive));
    }

    private Menu craftMenu(MenuItem... items) {
        return new Menu("craft_item", "Craft Item", Optional.empty(), 54, List.of(items));
    }

    private static MenuItem slot(int slot, String id, String name, String... lore) {
        return new MenuItem(slot, "minecraft:stone", Optional.ofNullable(id), 1, name, List.of(lore));
    }

    private boolean dim(Menu menu, int slot) {
        return harness.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu)
                .filter(mark -> mark.highlight().isPresent()).isPresent();
    }

    private void open(MenuContents contents) {
        var panels = harness.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        panels.update(contents, Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
    }

    @Test
    void dimsWhatTheGuardWouldStop() {
        CraftChoices.SESSION.of(harness.session().values()).select(
                harness.services().recipes().producing("HYPERION").getFirst(),
                Instant.parse("2026-12-14T12:00:00Z").toEpochMilli());
        harness.prices().name("GEM", "Blue Gem").lowestBin("GEM", 50_000);
        var blade = ItemReader.read(Map.of("id", "HYPERION"), "Crafted Blade",
                List.of("LEGENDARY SWORD", "Click to craft!"), 1).orElseThrow();
        var menu = craftMenu(slot(16, "HYPERION", "Crafted Blade", "LEGENDARY SWORD", "Click to craft!"),
                slot(23, "HYPERION", "Crafted Blade", "LEGENDARY SWORD", "Click to craft!"),
                slot(25, null, "Blue Gem", "RARE", "Click to craft!"),
                slot(34, null, "Relic", "LEGENDARY", "Click to craft!"));
        var contents = new MenuContents(Optional.of(menu), List.of(blade));
        open(contents);
        assertTrue(harness.services().slotOverlays().guide(10, menu).isPresent());
        assertTrue(dim(menu, 16));
        assertTrue(!dim(menu, 23), "the grid's own result");
        assertTrue(!dim(menu, 25), "cheap");
        assertTrue(dim(menu, 34), "legendary without a price");
        var tips = harness.services().tooltips();
        assertTrue(tips.lines(blade).stream().anyMatch(line -> line.text()
                .equals("Click twice to craft \u00b7 worth about 950M coins")));
        assertEquals("Click twice to craft \u00b7 price unknown",
                tips.iconLines(List.of("LEGENDARY", "Click to craft!"), false).getFirst().text());

        // The first click lights the suggestion up for as long as the second one counts.
        assertTrue(craft(blade).isPresent());
        assertTrue(!dim(menu, 16) && dim(menu, 34));
        harness.ticks(61);
        assertTrue(dim(menu, 16));

        settings.set(QuickCraftGuard.ALLOW, "crafted blade");
        assertTrue(!dim(menu, 16) && dim(menu, 34));
        settings.set(QuickCraftGuard.DIM, false);
        assertTrue(!dim(menu, 34));
        settings.set(QuickCraftGuard.DIM, true);
        assertTrue(dim(menu, 34));
        harness.kernel().events().post(new MenuChanged(Optional.empty(), Optional.of(menu)));
        assertTrue(!dim(menu, 34));
    }
}
