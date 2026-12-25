package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.TerminalLights.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Comfort;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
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
import java.util.OptionalInt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TerminalLightsTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private Instant now = Instant.EPOCH;
    private final List<Map<String, Object>> opened = new ArrayList<>();
    private final List<Map<String, Object>> cleared = new ArrayList<>();

    private final List<Map<String, Object>> resets = new ArrayList<>();

    private final List<Map<String, Object>> learned = new ArrayList<>();
    private static final Optional<SlotDecoration> GREEN = Optional.of(SlotDecoration.highlight(0x403adf86));
    private static final Optional<SlotDecoration> DIM = Optional.of(SlotDecoration.highlight(0x90000000));

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.services().triggers().listen(Id.of("dungeon.terminal_opened"), opened::add);
        game.services().triggers().listen(Id.of("dungeon.terminal_cleared"), cleared::add);
        game.services().triggers().listen(Id.of("dungeon.terminal_reset"), resets::add);
        game.services().triggers().listen(Id.of("dungeon.terminal_rule_learned"), learned::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "dungeon", null));
    }

    private void open() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Correct all the panes!"), 45));
    }

    private void contents(Integer... red) {
        var items = new ArrayList<SlotItem>();
        for (int slot : List.of(10, 11, 12, 19, 20, 21, 28, 29, 30)) {
            String colour = List.of(red).contains(slot) ? "red" : "lime";
            items.add(new SlotItem(slot, "minecraft:" + colour + "_stained_glass_pane",
                    null, items.size() + 1, GameText.of("Pane"), List.of(), false));
        }
        game.accept(new Facts.MenuContents(1, items));
    }

    private Optional<SlotDecoration> overlay(int slot) {
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu);
    }

    private void inactive() {
        assertTrue(values.get(TOTAL).isEmpty());
        assertTrue(values.get(RULE).isEmpty());
        assertTrue(values.get(LEFT).isEmpty());
    }

    @Test
    void settingsRenewCachedMarksAndDisableReleasesEverything() {
        open();
        inactive();
        contents(10, 11, 12);
        assertEquals(GREEN, overlay(10));
        assertEquals(DIM, overlay(19));
        var safe = values.publish(Comfort.SAFE_COLORS);
        safe.set(true);
        assertEquals("▶", overlay(10).orElseThrow().text().orElseThrow());
        assertEquals("✔", overlay(19).orElseThrow().text().orElseThrow());
        safe.set(false);
        assertEquals(9L, values.get(TOTAL).orElseThrow());
        assertEquals(3L, values.get(LEFT).orElseThrow());
        assertEquals("single", values.get(RULE).orElseThrow());
        contents(11, 12);
        assertEquals(2L, values.get(LEFT).orElseThrow());
        assertEquals(DIM, overlay(10));
        assertEquals(GREEN, overlay(11));
        settings.set(DIM_DONE, false);
        assertTrue(overlay(10).isEmpty());
        assertEquals(GREEN, overlay(11));
        settings.set(SHOW_COUNT, true);
        assertEquals(new SlotDecoration(Optional.of("2"), 0xffffff, OptionalInt.of(0x403adf86)),
                overlay(11).orElseThrow());
        assertEquals(GREEN, overlay(12));
        assertEquals(List.of(Map.of("terminal", "lights", "left", 3L, "total", 9L, "rule", "single")), opened);
        settings.set(Setting.toggle("dungeons.terminal_lights.enabled", true), false);
        game.kernel().features().refresh();
        inactive();
        assertTrue(overlay(11).isEmpty());
    }

    @Test
    void clearRequiresSnapshotAndResetRequiresSameMenu() {
        open();
        contents(10);
        game.accept(new Facts.MenuClosed(1));
        inactive();
        assertTrue(cleared.isEmpty());
        assertTrue(resets.isEmpty());
        now = now.plusSeconds(1);
        open();
        now = now.plusSeconds(1);
        contents(10, 11, 12, 19, 20, 21, 28, 29, 30);
        assertTrue(resets.isEmpty());
        now = now.plusMillis(250);
        contents();
        settings.set(SHOW_COUNT, true);
        assertEquals(0L, values.get(LEFT).orElseThrow());
        contents(10, 11, 12, 19, 20, 21, 28, 29, 30);
        contents();
        assertEquals(2, opened.size());
        assertEquals(List.of(Map.of("terminal", "lights", "done_before", 9L)), resets);
        assertEquals(List.of(Map.of("terminal", "lights", "total", 9L, "seconds", 1.25)), cleared);
    }

    @Test
    void floorAndOrder() {
        open();
        contents(10, 11);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("The Catacombs (F3)"))));
        inactive();
        assertTrue(overlay(10).isEmpty());
        settings.set(FLOOR7_ONLY, false);
        assertEquals(GREEN, overlay(10));
        settings.set(FLOOR7_ONLY, true);
        inactive();
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("The Catacombs (M7)"))));
        assertEquals(GREEN, overlay(10));
        assertEquals(2L, values.get(LEFT).orElseThrow());
        game.accept(new Facts.MenuOpened(1, GameText.of("Click in order!"), 45));
        contents(10, 11);
        inactive();
        assertEquals(GREEN, overlay(10));
        assertEquals(Optional.of(SlotDecoration.highlight(0x283adf86)), overlay(11));
        assertTrue(overlay(12).isEmpty());
    }

    @Test
    void learnsOnceAndMarksLitTargetsAcrossReopens() {
        open();
        contents(10, 11, 12, 20);
        contents(12, 19, 20);
        assertEquals("cross", values.get(RULE).orElseThrow());
        assertEquals(2L, values.get(LEFT).orElseThrow());
        assertEquals(GREEN, overlay(10));
        assertEquals(GREEN, overlay(11));
        assertEquals(DIM, overlay(21));
        for (int slot : List.of(12, 19, 20)) assertTrue(overlay(slot).isEmpty());
        settings.set(LEARN_RULE, false);
        assertEquals("single", values.get(RULE).orElseThrow());
        assertEquals(DIM, overlay(10));
        assertEquals(GREEN, overlay(12));
        settings.set(LEARN_RULE, true);
        assertEquals(GREEN, overlay(10));
        game.accept(new Facts.MenuClosed(1));
        now = now.plusSeconds(1); // Longer than the reopen after a click, so this is a new visit.
        open();
        contents(10, 11, 12, 20);
        assertEquals("cross", opened.getLast().get("rule"));
        contents(12, 19, 20);
        assertEquals(List.of(Map.of("terminal", "lights", "rule", "cross")), learned);

        // A two-cell board with only one red pane has no cross solution.
        game.accept(new Facts.MenuContents(1, List.of(
                new SlotItem(10, "minecraft:red_stained_glass_pane", null, 1, GameText.of("Pane"), List.of()),
                new SlotItem(11, "minecraft:lime_stained_glass_pane", null, 1, GameText.of("Pane"), List.of()))));
        assertEquals(GREEN, overlay(10));
        assertEquals(DIM, overlay(11));
        assertEquals(1L, values.get(LEFT).orElseThrow());
    }

    @Test
    void learningOffIgnoresCross() {
        settings.set(LEARN_RULE, false);
        open();
        contents(10, 11, 12, 20);
        contents(12, 19, 20);
        assertTrue(learned.isEmpty());
        assertEquals("single", values.get(RULE).orElseThrow());
        assertEquals(3L, values.get(LEFT).orElseThrow());
    }

    @Test
    void reopeningAfterEachClickIsOneVisit() {
        open();
        contents(10, 11, 12, 19, 20, 21, 28, 29, 30);
        for (var red : List.of(List.of(11, 12, 19, 20, 21, 28, 29, 30),
                List.of(10, 11, 12, 19, 20, 21, 28, 29, 30), List.<Integer>of())) {
            now = now.plusSeconds(1);
            game.accept(new Facts.MenuClosed(1));
            open();
            contents(red.toArray(Integer[]::new));
        }
        assertEquals(1, opened.size());
        assertEquals(1, resets.size());
        assertEquals(3.0, cleared.getFirst().get("seconds"));
    }
}
