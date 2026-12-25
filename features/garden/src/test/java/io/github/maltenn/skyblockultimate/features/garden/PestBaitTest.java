package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotSurface;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PestBaitTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private SkyblockState state;
    private final List<Map<String, Object>> events = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> Instant.parse("2026-12-17T10:00:00Z"),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        // The plot map stands beside the inventory; here only this feature's own card is measured.
        settings.set(Setting.toggle("garden.plot_map.enabled", true), false);
        values = game.kernel().services().get(Values.class);
        state = game.kernel().services().get(SkyblockState.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("garden");
        game.accept(new Facts.Chat(GameText.of("Profile ID: 12345678-1234-1234-1234-123456789ab1"), false));
        game.services().triggers().listen(Id.of("garden.trap_bait_wrong"), events::add);
    }

    @AfterEach
    void checkErrors() {
        assertEquals(List.of(), game.errors());
    }

    private void island(String name) {
        game.accept(new Facts.Location("mini70CE", "SKYBLOCK", null, name, null));
    }

    private void open(String name, String id) {
        game.accept(new Facts.MenuOpened(1, GameText.of(name), 27));
        contents(id);
    }

    private void contents(String id) {
        game.accept(new Facts.MenuContents(1, List.of(
                new SlotItem(11, id == null ? "minecraft:glass_pane" : "minecraft:paper", id, 1,
                        GameText.of("Item"), List.of()),
                new SlotItem(16, "minecraft:hopper", null, 1, GameText.of("Release"), List.of()))));
    }

    private SkyblockItem item(String id) {
        return new SkyblockItem(id, Optional.empty(), "", List.of(), 1, Optional.empty(),
                "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    private float height() {
        return game.services().menuPanels().update(new MenuContents(state.menu(), List.of()), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer())).height();
    }

    private String panel() {
        assertTrue(height() > 0);
        var canvas = new TextCanvas(100, 50);
        game.services().menuPanels().drawList().replay(canvas);
        return canvas.toString();
    }

    private Optional<SlotDecoration> mark() {
        var menu = state.menu().orElseThrow();
        return game.services().slotOverlays().menuSlotDecoration(menu.item(11).orElseThrow(), menu);
    }

    private Optional<SlotDecoration> player(SlotSurface surface) {
        return game.services().slotOverlays().playerSlotDecoration(3, Optional.of(item("CHEESE_FUEL")), surface);
    }

    private void cleared() {
        assertEquals(0, height());
        for (var key : List.of(PestBait.MENU, PestBait.BAIT, PestBait.PESTS, PestBait.MATCH, PestBait.ADVICE)) {
            assertTrue(values.get(key).isEmpty());
        }
        assertTrue(player(SlotSurface.INVENTORY).isEmpty());
        assertTrue(game.services().tooltips().lines(item("CHEESE_FUEL")).isEmpty());
    }

    @Test
    void titles() {
        for (String title : List.of("Pest Trap", "Mouse Trap", "Vermin Trap")) {
            open(title, "DUNG");
            assertTrue(height() > 0);
            assertEquals(title, values.get(PestBait.MENU).orElseThrow());
            assertEquals("Dung", values.get(PestBait.BAIT).orElseThrow());
            assertEquals("Fly, Beetle", values.get(PestBait.PESTS).orElseThrow());
            game.accept(new Facts.MenuClosed(1));
        }
        settings.set(Sprays.AIM, "Mite");
        open("SkyMart Pests", "CHEESE_FUEL");
        cleared();
        assertTrue(mark().isEmpty());
    }

    @Test
    void wrongOncePerOpenEvenWithSpraysOff() {
        settings.set(Setting.toggle("garden.sprays.enabled", true), false);
        game.kernel().features().refresh();
        settings.set(Sprays.AIM, "Mite");
        open("Pest Trap", "DUNG");
        assertEquals("Tasty Cheese", values.get(PestBait.ADVICE).orElseThrow());
        assertEquals("wrong", values.get(PestBait.MATCH).orElseThrow());
        contents("DUNG");
        contents("JELLY");
        assertEquals(List.of(Map.of("bait", "Dung", "target_pest", "Mite", "advice", "Tasty Cheese")), events);
        game.accept(new Facts.MenuClosed(1));
        open("Pest Trap", "DUNG");
        assertEquals(2, events.size());
    }

    @Test
    void noCropThenNamedPest() {
        open("Mouse Trap", "CHEESE_FUEL");
        assertEquals("unknown", values.get(PestBait.MATCH).orElseThrow());
        assertTrue(values.get(PestBait.ADVICE).isEmpty());
        assertTrue(mark().isEmpty());
        settings.set(Sprays.AIM, "Rat");
        assertEquals("ok", values.get(PestBait.MATCH).orElseThrow());
        assertTrue(mark().isPresent());
    }

    @Test
    void tintOnlyTargetAndOnlyInventory() {
        settings.set(Sprays.AIM, "Mite");
        open("Pest Trap", "DUNG");
        assertTrue(mark().isEmpty());
        contents("CHEESE_FUEL");
        var green = Optional.of(SlotDecoration.highlight(0x8056DF94));
        assertEquals(green, mark());
        assertEquals(green, player(SlotSurface.INVENTORY));
        assertTrue(player(SlotSurface.HOTBAR).isEmpty());
        settings.set(PestBait.SLOT_TINT, false);
        assertTrue(mark().isEmpty());
        assertTrue(player(SlotSurface.INVENTORY).isEmpty());
        settings.set(PestBait.SLOT_TINT, true);
        assertEquals(green, player(SlotSurface.INVENTORY));
        game.accept(new Facts.MenuClosed(1));
        assertTrue(player(SlotSurface.INVENTORY).isEmpty());
    }

    @Test
    void tooltip() {
        open("Pest Trap", "DUNG");
        var tips = game.services().tooltips();
        var dung = item("DUNG");
        assertEquals(List.of(new TooltipLine("Attracts Fly, Beetle", TooltipLine.GRAY)), tips.lines(dung));
        settings.set(Sprays.AIM, "Fly");
        assertEquals(List.of(new TooltipLine("Attracts Fly, Beetle · your target", TooltipLine.GREEN)), tips.lines(dung));
        assertTrue(tips.lines(item("WHEAT")).isEmpty());
        assertTrue(tips.lines(item("MOONDEW")).getFirst().text().endsWith(", not confirmed"));
        settings.set(PestBait.TOOLTIP, false);
        assertTrue(tips.lines(dung).isEmpty());
        settings.set(PestBait.TOOLTIP, true);
        game.accept(new Facts.MenuClosed(1));
        assertTrue(tips.lines(dung).isEmpty());
    }

    @Test
    void emptyTrap() {
        settings.set(Sprays.AIM, "Fly");
        open("Vermin Trap", null);
        assertTrue(values.get(PestBait.BAIT).isEmpty());
        assertEquals("none", values.get(PestBait.MATCH).orElseThrow());
        assertTrue(panel().contains("No bait in this trap"));
        assertTrue(events.isEmpty());
    }

    @Test
    void closeClears() {
        settings.set(Sprays.AIM, "Mite");
        open("Pest Trap", "CHEESE_FUEL");
        assertTrue(height() > 0);
        game.accept(new Facts.MenuClosed(1));
        cleared();
    }

    @Test
    void hubInactive() {
        island("hub");
        settings.set(Sprays.AIM, "Mite");
        open("Pest Trap", "CHEESE_FUEL");
        cleared();
        assertTrue(mark().isEmpty());
    }

    @Test
    void activateWithOpenTrapAndUpdatePrices() {
        var enabled = Setting.toggle("garden.pest_bait.enabled", true);
        settings.set(enabled, false);
        game.kernel().features().refresh();
        open("Pest Trap", "DUNG");
        cleared();
        settings.set(enabled, true);
        game.kernel().features().refresh();
        assertTrue(panel().contains("In trap"));
        // The bait in the trap is paid for: only the others show what they cost.
        game.prices().bazaar("DUNG", 7700, 7600);
        game.prices().bazaar("PLANT_MATTER", 1200, 1100);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        game.ticks(20);
        assertTrue(panel().contains("1.2k") && !panel().contains("7.7k"), panel());
        settings.set(PestBait.PRICES, false);
        game.ticks(20);
        assertFalse(panel().contains("1.2k"));
        settings.set(PestBait.PANEL, false);
        game.ticks(20);
        assertEquals(0, height());
    }

    private List<MenuButtons.MenuButton> buttons() {
        return game.services().menuButtons().buttons(state.menu());
    }

    @Test
    void aButtonFetchesTheRightBaitOnlyWhenItHelps() {
        settings.set(Sprays.AIM, "Mite");
        open("Pest Trap", "DUNG");
        assertEquals(List.of(), buttons(), "the sacks are not known");
        var stock = values.publish(SackStock.STOCK);
        stock.set(new SackStock(List.of(
                new SackStock.Entry("Tasty Cheese", Optional.of("CHEESE_FUEL"), 40, true, 0))));
        assertEquals(1, buttons().size());
        assertEquals("gfs CHEESE_FUEL 40", buttons().getFirst().command());
        contents("CHEESE_FUEL");
        assertEquals(List.of(), buttons(), "already in the trap");
        contents("DUNG");
        settings.set(PestBait.FETCH, false);
        assertEquals(List.of(), buttons());
        settings.set(PestBait.FETCH, true);
        stock.set(new SackStock(List.of()));
        assertEquals(List.of(), buttons());
        game.accept(new Facts.MenuClosed(1));
        assertEquals(List.of(), buttons());
    }
}
