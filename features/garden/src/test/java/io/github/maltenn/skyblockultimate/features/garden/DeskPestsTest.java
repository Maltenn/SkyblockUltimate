package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.garden.DeskPests.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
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
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.Test;

class DeskPestsTest {
    private static final PlotBookTest.Capture CAPTURE = PlotBookTest.capture();
    private static final String PLOTS = "3, 5, 6, 7, 13, 15, 16";
    private final List<Map<String, Object>> events = new ArrayList<>();
    private final ElementLayout layout = new ElementLayout(new FixedWidthMeasurer());
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private SkyblockState state;

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        // The plot map stands beside the inventory; here only this feature's own card is measured.
        settings.set(Setting.toggle("garden.plot_map.enabled", true), false);
        values = game.session().values();
        state = game.kernel().services().get(SkyblockState.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "garden", null));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 12345678-1234-1234-1234-123456789ab1"), false));
        game.prices().bazaar("COMPOST", 10, 8);
        game.services().triggers().listen(Id.of("garden.desk_pests_seen"), events::add);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void open() {
        game.accept(CAPTURE.open());
        game.accept(CAPTURE.contents());
    }

    private void tab(String plots) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                List.of("               Info", "Area: Garden", " Server: mini70CE", "Pests:",
                        " Alive: 8", " Plots: " + plots, " Spray: None", " Cooldown: 1m 20s")
                        .stream().map(GameText::of).toList()));
    }

    private Optional<SlotDecoration> mark(int slot) {
        Menu menu = state.menu().orElseThrow();
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu);
    }

    private float height() {
        return game.services().menuPanels().update(new MenuContents(state.menu(), List.of()), Themes.MODERN, layout).height();
    }

    private String panel() {
        assertTrue(height() > 0);
        var canvas = new TextCanvas(100, 60);
        game.services().menuPanels().drawList().replay(canvas);
        return canvas.toString();
    }

    @Test void recordedMenuAndStackedCosts() {
        open();
        assertEquals("2", mark(12).orElseThrow().text().orElseThrow());
        assertEquals(0x70F7768E, mark(12).orElseThrow().highlight().orElseThrow());
        assertEquals("1", mark(3).orElseThrow().text().orElseThrow());
        assertEquals(0x40F7768E, mark(3).orElseThrow().highlight().orElseThrow());
        assertTrue(mark(13).isEmpty());
        assertTrue(mark(22).isEmpty());
        assertEquals(8L, values.get(TOTAL).orElseThrow());
        assertEquals(7L, values.get(INFESTED).orElseThrow());
        assertEquals("5 · CLEARED", values.get(TOP).orElseThrow());
        assertFalse(values.get(MISMATCH).orElseThrow());
        assertEquals("12.8k", mark(2).orElseThrow().text().orElseThrow());
        float both = height();
        settings.set(PANEL, false);
        assertTrue(height() > 0 && height() < both);
        assertEquals(List.of(Map.of("pests", 8L, "plots", 7L, "top", "5 · CLEARED", "mismatch", false)), events);
    }

    @Test void liveTabInvalidatesCachedAnswers() {
        tab(PLOTS);
        open();
        assertEquals(PLOTS, values.get(Pests.PLOTS).orElseThrow());
        assertFalse(values.get(MISMATCH).orElseThrow());
        assertTrue(mark(4).isEmpty());
        assertTrue(panel().contains("Pest cooldown"));
        tab("3, 5, 6, 7, 9, 13, 15, 16");
        assertTrue(values.get(MISMATCH).orElseThrow());
        assertEquals("?", mark(4).orElseThrow().text().orElseThrow());
        assertEquals(0x80FFAC42, mark(4).orElseThrow().highlight().orElseThrow());
        assertTrue(panel().contains("only in the tab list"));
        assertTrue(panel().contains("open this again"));
        settings.set(TAB_CHECK, false);
        assertTrue(mark(4).isEmpty());
        assertFalse(panel().contains("open this again"));
        assertTrue(values.get(MISMATCH).orElseThrow());
        settings.set(TAB_CHECK, true);
        assertTrue(mark(4).isPresent());
        tab(PLOTS);
        assertTrue(mark(4).isEmpty());
        assertEquals(1, events.size());
    }

    @Test void nextPlotByNumberOrName() {
        settings.set(Setting.toggle("garden.pest_finder.enabled", true), false);
        game.kernel().features().refresh();
        settings.set(PlotCosts.PANEL, false);
        open();
        try (var next = values.publish(PestFinder.NEXT_PLOT)) {
            for (String target : List.of("5", "CLEARED")) {
                next.set(target);
                String text = panel();
                assertTrue(text.lines().anyMatch(line -> line.contains("CLEARED") && line.contains("Next")), text);
            }
        }
    }

    @Test void independentSettings() {
        settings.set(PlotCosts.PANEL, false);
        open();
        settings.set(TINT, false);
        assertTrue(mark(12).orElseThrow().highlight().isEmpty());
        assertEquals("2", mark(12).orElseThrow().text().orElseThrow());
        settings.set(COUNT, false);
        assertTrue(mark(12).isEmpty());
        settings.set(TINT, true);
        assertTrue(mark(12).orElseThrow().text().isEmpty());
        assertTrue(mark(12).orElseThrow().highlight().isPresent());
        settings.set(PANEL, false);
        assertEquals(0, height());
    }

    private void cleared() {
        assertTrue(values.get(TOTAL).isEmpty());
        assertTrue(values.get(INFESTED).isEmpty());
        assertTrue(values.get(TOP).isEmpty());
        assertTrue(values.get(MISMATCH).isEmpty());
    }

    @Test void gatesCloseAndReopen() {
        for (String title : List.of("Desk", "Pest Trap")) {
            game.accept(new Facts.MenuOpened(CAPTURE.open().containerId(), GameText.of(title), 54));
            game.accept(CAPTURE.contents());
            cleared();
        }
        game.accept(CAPTURE.open());
        cleared();
        assertTrue(events.isEmpty());
        game.accept(CAPTURE.contents());
        game.accept(CAPTURE.contents());
        assertEquals(1, events.size());
        game.accept(new Facts.MenuClosed(CAPTURE.open().containerId()));
        cleared();
        assertEquals(0, height());
        open();
        assertEquals(2, events.size());
    }

    @Test void cleanMenuThenTabOnlyThenUpdatedContents() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Configure Plots"), 54));
        plot(List.of());
        assertEquals(0L, values.get(TOTAL).orElseThrow());
        assertTrue(values.get(TOP).isEmpty());
        assertTrue(events.isEmpty());
        tab("5");
        assertEquals(List.of(Map.of("pests", 0L, "plots", 0L, "top", "", "mismatch", true)), events);
        // As captured live on 2026-12-14: private-use pest icons around the count.
        plot(List.of(GameText.of("\uE07F This plot has 5 \uE07F Pests!")));
        assertEquals(0xA0F7768E, mark(12).orElseThrow().highlight().orElseThrow());
        assertFalse(values.get(MISMATCH).orElseThrow());
        assertEquals(1, events.size());
    }

    @Test void sprayOwnPlotAndPastingShareOneSlot() {
        game.accept(new Facts.Chat(GameText.of("SPRAYONATOR! You sprayed Plot - CLEARED with Compost!"), false));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of(" ⏣ Plot - CLEARED  x2"))));
        open();
        var all = mark(12).orElseThrow();
        assertEquals("2", all.text().orElseThrow());
        assertEquals(0x70F7768E, all.highlight().orElseThrow());
        assertEquals("30m", all.corner().orElseThrow());
        assertEquals(0xFF7AA2F7, all.outline().orElseThrow());
        assertTrue(mark(13).isEmpty());
        settings.set(SPRAYS, false);
        settings.set(HERE, false);
        assertTrue(mark(12).orElseThrow().corner().isEmpty());
        assertTrue(mark(12).orElseThrow().outline().isEmpty());
        game.accept(new Facts.MenuOpened(1, GameText.of("Configure Plots"), 54));
        plot(List.of(GameText.of("Pasting in progress:"), GameText.of("12%")));
        assertEquals(0x5089DDFF, mark(12).orElseThrow().highlight().orElseThrow());
        assertTrue(mark(12).orElseThrow().text().isEmpty());
    }

    private void plot(List<GameText> lore) {
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(12, "minecraft:grass_block", null, 1,
                GameText.of("Plot - CLEARED"), lore))));
    }
}
