package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class TerminalMelodyTest {
    private ReplayHarness game;
    private Values values;
    private final List<Map<String, Object>> opened = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.services().triggers().listen(Id.of("dungeon.terminal_opened"), opened::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "dungeon", null));
    }

    private void show(int rows, int row, int column, int target) {
        var items = new ArrayList<SlotItem>();
        for (int r = 0; r <= rows + 1; r++) {
            boolean border = r == 0 || r > rows;
            for (int c = 1; c <= 5; c++) {
                String colour = border ? c == target ? "magenta" : "black"
                        : r == row ? c == column ? "lime" : "red" : "white";
                items.add(item(r * 9 + c, colour + "_stained_glass_pane"));
            }
            if (!border) items.add(item(r * 9 + 7, r == row ? "lime_terracotta" : "red_terracotta"));
        }
        game.accept(new Facts.MenuContents(1, items));
    }

    private static SlotItem item(int slot, String id) {
        return new SlotItem(slot, "minecraft:" + id, null, 1, GameText.of("x"), List.of());
    }

    private Optional<SlotDecoration> overlay(int slot) {
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu);
    }

    @Test
    void buttonLightsOnlyWhileThePointerIsInTheColumn() {
        for (int rows : new int[] {3, 4}) {
            game.accept(new Facts.MenuOpened(1, GameText.of("Click the button on time!"), 54));
            for (int row = 1; row <= rows; row++) {
                for (int column = 1; column <= 5; column++) {
                    show(rows, row, column, 4);
                    boolean now = column == 4;
                    assertEquals(now, overlay(row * 9 + 7).isPresent());
                    assertEquals(now ? TerminalMelody.NOW : TerminalMelody.COLUMN,
                            overlay(row * 9 + 4).orElseThrow().highlight().getAsInt());
                    if (!now) assertTrue(overlay(row * 9 + column).isEmpty());
                    assertEquals((long) rows + 1 - row, values.get(TerminalMelody.LEFT).orElseThrow());
                }
            }
            assertEquals((long) rows, values.get(TerminalMelody.TOTAL).orElseThrow());
            game.accept(new Facts.MenuClosed(1));
            assertTrue(values.get(TerminalMelody.LEFT).isEmpty());
        }
        assertEquals(List.of(Map.of("terminal", "melody", "left", 3L, "total", 3L),
                Map.of("terminal", "melody", "left", 4L, "total", 4L)), opened);
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test
    void settingsAndHalfLoadedMenu() {
        var settings = game.kernel().services().get(Settings.class);
        game.accept(new Facts.MenuOpened(1, GameText.of("Click the button on time!"), 54));
        game.accept(new Facts.MenuContents(1, List.of(item(2, "magenta_stained_glass_pane"))));
        assertTrue(values.get(TerminalMelody.LEFT).isEmpty());
        show(3, 1, 2, 2);
        settings.set(TerminalMelody.BUTTON, false);
        assertTrue(overlay(16).isEmpty());
        assertTrue(overlay(11).isPresent());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("The Catacombs (F5)"))));
        assertTrue(values.get(TerminalMelody.LEFT).isEmpty());
    }
}
