package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.TerminalText.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Comfort;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.Values;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TerminalTextTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private Instant now = Instant.EPOCH;
    private final List<Map<String, Object>> opened = new ArrayList<>();
    private final List<Map<String, Object>> cleared = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.services().triggers().listen(Id.of("dungeon.terminal_opened"), opened::add);
        game.services().triggers().listen(Id.of("dungeon.terminal_cleared"), cleared::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "dungeon", null));
    }

    private void open() {
        game.accept(new Facts.MenuOpened(1, GameText.of("What starts with: 'S'?"), 54));
    }

    private void contents(int remaining) {
        var items = new ArrayList<SlotItem>();
        for (int i = 0; i < 4; i++) {
            items.add(new SlotItem(10 + i, "minecraft:stone", null, 3, GameText.of("Stone"), List.of(),
                    i >= remaining));
        }
        items.add(new SlotItem(14, "minecraft:apple", null, 1, GameText.of("Apple"), List.of()));
        game.accept(new Facts.MenuContents(1, items));
    }

    private Optional<SlotDecoration> overlay(int slot) {
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu);
    }

    private void inactive() {
        assertTrue(values.get(TERMINAL).isEmpty());
        assertTrue(values.get(LETTER).isEmpty());
        assertTrue(values.get(LEFT).isEmpty());
    }

    @Test
    void progressUsesVisibleGlintAndTimesFromOpen() {
        open();
        inactive();
        assertTrue(opened.isEmpty());
        now = now.plusSeconds(1);
        contents(3);
        assertEquals("starts_with", values.get(TERMINAL).orElseThrow());
        assertEquals("S", values.get(LETTER).orElseThrow());
        assertEquals(3L, values.get(LEFT).orElseThrow());
        assertEquals(Optional.of(SlotDecoration.highlight(0x403adf86)), overlay(12));
        assertEquals(Optional.of(SlotDecoration.highlight(0x90000000)), overlay(14));
        assertTrue(overlay(13).isEmpty());
        var safe = values.publish(Comfort.SAFE_COLORS);
        safe.set(true);
        assertEquals("▶", overlay(12).orElseThrow().text().orElseThrow());
        assertEquals("✖", overlay(14).orElseThrow().text().orElseThrow());
        safe.set(false);
        settings.set(DIM_OTHERS, false);
        assertTrue(overlay(14).isEmpty());
        assertTrue(overlay(12).isPresent());
        contents(2);
        assertEquals(2L, values.get(LEFT).orElseThrow());
        assertTrue(overlay(12).isEmpty());
        assertTrue(cleared.isEmpty());
        now = now.plusMillis(1250);
        contents(0);
        contents(0);
        assertEquals(List.of(Map.of("terminal", "starts_with", "letter", "S", "left", 3L)), opened);
        assertEquals(List.of(Map.of("terminal", "starts_with", "letter", "S", "seconds", 2.25)), cleared);
        game.accept(new Facts.MenuClosed(1));
        inactive();
        now = now.plusSeconds(1);
        open();
        contents(2);
        assertEquals(2, opened.size());
        assertTrue(overlay(14).isEmpty());
    }

    @Test
    void floorAndTitleGuard() {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("The Catacombs (F3)"))));
        open();
        contents(3);
        inactive();
        assertTrue(overlay(10).isEmpty());
        assertTrue(opened.isEmpty());
        settings.set(FLOOR7_ONLY, false);
        assertTrue(overlay(10).isPresent());
        settings.set(FLOOR7_ONLY, true);
        assertTrue(overlay(10).isEmpty());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("The Catacombs (M7)"))));
        assertTrue(overlay(10).isPresent());
        assertEquals(1, opened.size());
        assertEquals(3L, values.get(LEFT).orElseThrow());
        game.accept(new Facts.MenuOpened(1, GameText.of("Large Chest"), 54));
        contents(3);
        inactive();
        assertTrue(overlay(10).isEmpty());
    }
}
