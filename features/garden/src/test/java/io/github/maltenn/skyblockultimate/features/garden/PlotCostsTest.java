package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.garden.PlotCosts.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.Test;

class PlotCostsTest {
    private final PlotBookTest.Capture capture = PlotBookTest.capture();
    private final ElementLayout layout = new ElementLayout(new FixedWidthMeasurer());
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private Menu menu;

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        values = game.session().values();
        // Isolate PlotCosts from the default-on Desk pest overlay (DeskPestsTest covers both together).
        settings.set(Setting.toggle("garden.desk_pests.enabled", true), false);
        game.kernel().features().refresh();
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "garden", null));
        profile(1);
        game.prices().bazaar("COMPOST", 10, 8);
        game.accept(capture.open());
        game.accept(capture.contents());
        menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private void profile(int id) {
        game.accept(new Facts.Chat(GameText.of("Profile ID: 12345678-1234-1234-1234-123456789ab" + id), false));
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private Optional<SlotDecoration> mark(int slot) {
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu);
    }

    private float height(int slot) {
        var panels = game.services().menuPanels();
        return slot < 0 ? panels.update(new MenuContents(Optional.of(menu), List.of()), Themes.MODERN, layout).height()
                : panels.hover(menu, menu.item(slot).orElseThrow(), false, Themes.MODERN, layout).height();
    }

    @Test void recordedMenu() {
        assertEquals(5L, values.get(LOCKED).orElseThrow());
        assertEquals(1120L, values.get(NEXT_COMPOST).orElseThrow());
        assertEquals("c", values.get(NEXT_GROUP).orElseThrow());
        assertEquals(8320L, values.get(LEFT_COMPOST).orElseThrow());
        assertEquals(11200, values.get(NEXT_COST).orElseThrow());
        assertEquals(83200, values.get(LEFT_COST).orElseThrow());
        assertFalse(values.get(READY).orElseThrow());
        assertFalse(values.get(ESTIMATED).orElseThrow());
        assertTrue(height(-1) > 0);
        assertTrue(height(2) > 0);
        assertEquals(0, height(3));
        assertTrue(mark(3).isEmpty());
        assertEquals("12.8k", mark(2).orElseThrow().text().orElseThrow());
        settings.set(PRICE_SOURCE, "order");
        assertEquals(8960, values.get(NEXT_COST).orElseThrow());
        settings.set(SLOT_TEXT, "compost");
        settings.set(COLOR_COMPOST, "AA001122");
        assertEquals("1.3k", mark(2).orElseThrow().text().orElseThrow());
        assertEquals(0xAA001122, mark(2).orElseThrow().highlight().orElseThrow());
        settings.set(SLOT_TEXT, "off");
        settings.set(TINT, false);
        assertTrue(mark(2).isEmpty());
        var lore = menu.item(2).orElseThrow().lore();
        var tips = game.services().tooltips();
        assertEquals(1, tips.iconLines(lore, false).size());
        assertTrue(tips.iconLines(lore, true).getFirst().text().contains("1,280 Compost"));
        game.accept(new Facts.MenuClosed(capture.open().containerId()));
        assertTrue(tips.iconLines(lore, false).isEmpty());
        assertEquals(0, height(-1));
        assertEquals(0, height(2));
        game.prices().bazaar("ENCHANTED_COMPOST", 900, 800);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(41600, values.get(LEFT_COST).orElseThrow());
    }

    @Test void profileAndUnlock() {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("garden.plot_unlocked"), events::add);
        profile(2);
        assertTrue(values.get(LOCKED).isEmpty());
        assertTrue(values.get(LEFT_COST).isEmpty());
        profile(1);
        assertEquals(8320L, values.get(LEFT_COMPOST).orElseThrow());
        var items = capture.contents().items().stream().map(item -> item.slot() == 29
                ? new SlotItem(29, "minecraft:emerald", null, 1, GameText.of("Plot - Beans"), List.of())
                : item).toList();
        var bought = new Facts.MenuContents(capture.open().containerId(), items);
        game.accept(bought);
        game.accept(bought);
        assertEquals(4L, values.get(LOCKED).orElseThrow());
        assertEquals(List.of(Map.of("plot", 17L, "group", "c", "name", "Beans", "compost", 1120L,
                "estimated", false)), events);
    }

    @Test void composterComparisonRefreshesWithoutAnotherMenu() {
        settings.set(Setting.toggle("garden.composter_cost.enabled", true), false);
        game.kernel().features().refresh();
        var lore = menu.item(2).orElseThrow().lore();
        var tips = game.services().tooltips();
        try (var own = values.publish(ComposterCost.COST_PER_COMPOST)) {
            own.set(5.0);
            assertTrue(tips.iconLines(lore, true).getFirst().text().contains("Composter 6.4k"));
            own.set(10.0);
            assertTrue(tips.iconLines(lore, true).getFirst().text().contains("Composter 12.8k"));
            settings.set(COMPARE, false);
            assertFalse(tips.iconLines(lore, true).getFirst().text().contains("Composter"));
            settings.set(TOOLTIP, false);
            assertTrue(tips.iconLines(lore, false).isEmpty());
        }
    }

    @Test void disabled() {
        assertTrue(mark(2).isPresent());
        settings.set(Setting.toggle("garden.plot_cost.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(values.get(LOCKED).isEmpty());
        assertEquals(0, height(-1));
        assertEquals(0, height(2));
        assertTrue(mark(2).isEmpty());
    }
}
