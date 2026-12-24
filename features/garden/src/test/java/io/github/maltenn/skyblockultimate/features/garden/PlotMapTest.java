package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlotMapTest {
    private static final MenuContents INVENTORY = new MenuContents(Optional.empty(), List.of());
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().services().get(Settings.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("garden");
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    private void location(String island) {
        game.accept(new Facts.Location("mini70CE", "SKYBLOCK", null, island, null));
    }

    private Size draw(MenuContents contents) {
        game.services().menuPanels().refresh();
        return game.services().menuPanels().update(contents, Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
    }

    /** Every tile under a fine sweep of the panel, by its tooltip's title, in reading order. */
    private Map<String, PanelPart> tiles() {
        var size = draw(INVENTORY);
        var found = new LinkedHashMap<String, PanelPart>();
        for (float y = 0; y < size.height(); y += 3) {
            for (float x = 0; x < size.width(); x += 3) {
                game.services().menuPanels().partAt(x, y)
                        .ifPresent(part -> found.putIfAbsent(part.tip().orElseThrow().name(), part));
            }
        }
        return found;
    }

    private static String command(PanelPart part) {
        return part.click().orElseThrow().command();
    }

    private void menu() {
        var capture = PlotBookTest.capture();
        game.accept(capture.open());
        game.accept(capture.contents());
        game.accept(new Facts.MenuClosed(capture.open().containerId()));
    }

    private void tab(int alive, String plots) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                List.of("               Info", "Area: Garden", " Server: mini70CE", "Pests:",
                        " Alive: " + alive, " Plots: " + plots, " Spray: None").stream().map(GameText::of).toList()));
        game.ticks(5);
    }

    @Test
    void onlyBesideTheInventoryInTheGarden() {
        assertTrue(draw(INVENTORY).width() > 0);
        assertEquals(Size.ZERO, draw(new MenuContents(Optional.of(new Menu(Menu.UNKNOWN, "Desk", Optional.empty(), 54, List.of())), List.of())));
        location("hub");
        assertEquals(Size.ZERO, draw(INVENTORY));
        location("garden");
        settings.set(Setting.toggle("garden.plot_map.enabled", true), false);
        game.kernel().features().refresh();
        assertEquals(Size.ZERO, draw(INVENTORY));
    }

    @Test
    void worksBeforeTheMenuWasEverOpened() {
        var tiles = tiles();
        assertEquals(25 + 3, tiles.size(), "24 plots, the Barn and the three buttons");
        assertEquals(List.of("§bPlot 21", "§bPlot 13", "§bPlot 9", "§bPlot 14", "§bPlot 22"),
                tiles.keySet().stream().limit(5).toList());
        assertEquals("tptoplot 9", command(tiles.get("§bPlot 9")));
        assertEquals("tptoplot barn", command(tiles.get("§bThe Barn")));
        assertTrue(tiles.get("§bPlot 9").tip().orElseThrow().lore().getFirst().contains("Open Configure Plots"));
    }

    @Test
    void buttonsBelowTheMap() {
        var tiles = tiles();
        assertEquals("desk", command(tiles.get("Desk")));
        assertEquals("warp garden", command(tiles.get("Spawn")));
        assertTrue(tiles.get("Set spawn").click().isEmpty(), "one stray click must not move the spawn");
        tiles.get("Set spawn").local().orElseThrow().run();
        assertEquals("setspawn", command(tiles().get("Click again")));
        now = now.plusSeconds(4);
        assertTrue(tiles().containsKey("Set spawn"));
        assertFalse(tiles().containsKey("Call Phillip"));
        settings.set(PlotMap.BUTTONS, false);
        assertEquals(25, tiles().size());
    }

    @Test
    void namesIconsLocksPestsAndSprays() {
        menu();
        tab(4, "5, 11");
        game.accept(new Facts.Chat(GameText.of(SprayPatterns.SPRAYED.examples().getFirst()), false));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("8:50am"), GameText.of("Plot - 6"))));
        game.ticks(20);
        var tiles = tiles();
        var five = tiles.get("§bPlot 5 · CLEARED");
        assertEquals("tptoplot CLEARED", command(five));
        assertEquals("Teleport", five.click().orElseThrow().label());
        assertEquals("minecraft:emerald", five.tip().orElseThrow().itemId());
        assertTrue(five.tip().orElseThrow().lore().contains("§7Preset: §fFullInfinite1"));
        assertTrue(five.tip().orElseThrow().lore().stream().anyMatch(s -> s.startsWith("§7Pests: §c")), five.toString());
        var locked = tiles.get("§bPlot 21");
        assertTrue(locked.click().isEmpty());
        assertEquals(List.of("§7Locked"), locked.tip().orElseThrow().lore());
        assertEquals(List.of("§7Greenhouse"), tiles.get("§bPlot 1").tip().orElseThrow().lore());
        assertEquals(List.of("§7You are here", "§7Spray: §aCompost §7· 30m", "§7Preset: §fPUMPMELSHROOMMEGA"),
                tiles.get("§bPlot 6").tip().orElseThrow().lore());
        now = now.plusSeconds(1801);
        assertFalse(tiles().get("§bPlot 6").tip().orElseThrow().lore().toString().contains("Spray"));
        settings.set(PlotMap.CLICK, false);
        assertTrue(tiles().values().stream().allMatch(part -> part.click().isEmpty()));
    }

    @Test
    void tabListAloneStillMarksInfestedPlots() {
        settings.set(Setting.toggle("garden.pest_finder.enabled", true), false);
        settings.set(Setting.toggle("garden.plots.enabled", true), false);
        game.kernel().features().refresh();
        tab(4, "5, 11");
        assertTrue(tiles().get("§bPlot 5").tip().orElseThrow().lore().contains("§7Pests: §c1 or more"));
        assertFalse(tiles().get("§bPlot 6").tip().orElseThrow().lore().toString().contains("Pests"));
    }

    @Test
    void aNameTheCommandCannotTakeHasNoClick() {
        for (String name : List.of("a;b", "x && y", "§c", "two\nlines")) {
            assertTrue(PlotMap.button(new PlotMapCard.Tile(new PlotGrid.Cell(0, 0), "21", name, "minecraft:stone",
                    true, false, false, 0, true, -1, "", List.of())).isEmpty(), name);
        }
    }
}
