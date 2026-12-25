package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.TerminalOrder.*;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TerminalOrderTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private Instant now = Instant.EPOCH;
    private final List<Map<String, Object>> opened = new ArrayList<>();
    private final List<Map<String, Object>> cleared = new ArrayList<>();

    private final List<Map<String, Object>> resets = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.services().triggers().listen(Id.of("dungeon.terminal_opened"), opened::add);
        game.services().triggers().listen(Id.of("dungeon.terminal_cleared"), cleared::add);
        game.services().triggers().listen(Id.of("dungeon.terminal_reset"), resets::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "dungeon", null));
    }

    private void open() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Click in order!"), 36));
    }

    private void contents(int done) {
        var items = new ArrayList<SlotItem>();
        for (int number = 1; number <= 4; number++) {
            String colour = number <= done ? "lime" : "red";
            items.add(new SlotItem(9 + number, "minecraft:" + colour + "_stained_glass_pane",
                    null, number, GameText.of("Pane"), List.of()));
        }
        items.add(new SlotItem(14, "minecraft:stone", null, 1, GameText.of("Stone"), List.of()));
        game.accept(new Facts.MenuContents(1, items));
    }

    private Optional<SlotDecoration> overlay(int slot) {
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu);
    }

    private void inactive() {
        assertTrue(values.get(TOTAL).isEmpty());
        assertTrue(values.get(NEXT).isEmpty());
        assertTrue(values.get(LEFT).isEmpty());
    }

    @Test
    void marksFollowSnapshotsAndSettingsImmediately() {
        open();
        inactive();
        assertTrue(opened.isEmpty());
        contents(0);
        assertEquals(1L, values.get(NEXT).orElseThrow());
        assertEquals(4L, values.get(LEFT).orElseThrow());
        assertEquals(4L, values.get(TOTAL).orElseThrow());
        assertEquals(Optional.of(SlotDecoration.highlight(0x403adf86)), overlay(10));
        assertEquals(Optional.of(SlotDecoration.highlight(0x283adf86)), overlay(11));
        assertEquals(Optional.of(SlotDecoration.highlight(0x183adf86)), overlay(12));
        assertTrue(overlay(13).isEmpty());
        assertTrue(overlay(14).isEmpty());
        var safe = values.publish(Comfort.SAFE_COLORS);
        safe.set(true);
        assertEquals("▶", overlay(10).orElseThrow().text().orElseThrow());
        assertEquals("+1", overlay(11).orElseThrow().text().orElseThrow());
        assertEquals("+2", overlay(12).orElseThrow().text().orElseThrow());
        safe.set(false);
        contents(1);
        assertTrue(overlay(10).isEmpty());
        assertEquals(Optional.of(SlotDecoration.highlight(0x403adf86)), overlay(11));
        assertEquals(Optional.of(SlotDecoration.highlight(0x283adf86)), overlay(12));
        settings.set(AHEAD, 0L);
        assertTrue(overlay(12).isEmpty());
        assertTrue(overlay(10).isEmpty());
        settings.set(DIM_DONE, true);
        assertEquals(Optional.of(SlotDecoration.highlight(0x90000000)), overlay(10));
        safe.set(true);
        assertEquals("✔", overlay(10).orElseThrow().text().orElseThrow());
        safe.set(false);
        assertTrue(overlay(14).isEmpty());
        settings.set(Setting.toggle("dungeons.terminal_order.enabled", true), false);
        game.kernel().features().refresh();
        inactive();
        assertTrue(overlay(10).isEmpty());
        assertTrue(overlay(11).isEmpty());
    }

    @Test
    void resetAndClearUseOnlyVisibleProgressWithinOneOpen() {
        open();
        now = now.plusSeconds(1);
        contents(2);
        assertEquals(3L, values.get(NEXT).orElseThrow());
        contents(0);
        contents(0);
        assertEquals(1L, values.get(NEXT).orElseThrow());
        assertEquals(Optional.of(SlotDecoration.highlight(0x403adf86)), overlay(10));
        assertEquals(List.of(Map.of("terminal", "order", "done_before", 2L)), resets);
        assertTrue(cleared.isEmpty());
        now = now.plusMillis(1250);
        contents(4);
        contents(4);
        assertTrue(values.get(NEXT).isEmpty());
        assertEquals(0L, values.get(LEFT).orElseThrow());
        assertEquals(List.of(Map.of("terminal", "order", "left", 2L, "total", 4L)), opened);
        assertEquals(List.of(Map.of("terminal", "order", "seconds", 2.25, "total", 4L)), cleared);
        game.accept(new Facts.MenuClosed(1));
        inactive();
        now = now.plusSeconds(1);
        open();
        contents(0);
        assertEquals(2, opened.size());
        assertEquals(1, resets.size());
    }

    @Test
    void floorAndStartsWith() {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("The Catacombs (F3)"))));
        open();
        contents(0);
        inactive();
        assertTrue(overlay(10).isEmpty());
        assertTrue(opened.isEmpty());
        settings.set(FLOOR7_ONLY, false);
        assertTrue(overlay(10).isPresent());
        settings.set(FLOOR7_ONLY, true);
        assertTrue(overlay(10).isEmpty());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("The Catacombs (M7)"))));
        assertEquals(1L, values.get(NEXT).orElseThrow());
        assertTrue(overlay(10).isPresent());
        assertEquals(1, opened.size());
        game.accept(new Facts.MenuOpened(1, GameText.of("What starts with: 'S'?"), 36));
        contents(0);
        inactive();
        assertTrue(overlay(10).isEmpty());
        assertEquals(Optional.of(SlotDecoration.highlight(0x403adf86)), overlay(14));
        assertEquals(1L, values.get(TerminalText.LEFT).orElseThrow());
        assertEquals("starts_with", opened.getLast().get("terminal"));
    }

    /** Hypixel answers each click by closing the screen and opening it again. */
    private void reopen(int done) {
        game.accept(new Facts.MenuClosed(1));
        now = now.plusMillis(50);
        open();
        contents(done);
    }

    @Test
    void reopeningAfterEachClickIsOneVisit() {
        open();
        contents(0);
        now = now.plusSeconds(1);
        reopen(1);
        now = now.plusSeconds(1);
        reopen(2);
        reopen(0);
        assertEquals(List.of(Map.of("terminal", "order", "done_before", 2L)), resets);
        now = now.plusSeconds(1);
        reopen(4);
        assertEquals(1, opened.size());
        assertEquals(List.of(Map.of("terminal", "order", "seconds", 3.2, "total", 4L)), cleared);
    }

    @Test
    void walkingAwayStartsANewVisit() {
        open();
        contents(2);
        game.accept(new Facts.MenuClosed(1));
        now = now.plusSeconds(5);
        open();
        contents(0);
        assertEquals(2, opened.size());
        assertTrue(resets.isEmpty());
        now = now.plusSeconds(1);
        contents(4);
        assertEquals(1.0, cleared.getFirst().get("seconds"));
    }

    private void click(int slot) {
        game.kernel().events().post(new io.github.maltenn.skyblockultimate.api.item.MenuClick(slot, 0, now.toEpochMilli()));
    }

    @Test
    void ownClicksMoveTheMarksAtOnceAndAQuickReopenGoesOn() {
        var green = Optional.of(SlotDecoration.highlight(0x403adf86));
        open();
        contents(0);
        click(10);
        assertEquals(green, overlay(11));
        click(11);
        assertEquals(green, overlay(12));
        assertEquals(3L, values.get(NEXT).orElseThrow());
        click(13);
        assertEquals(green, overlay(12), "a wrong click moves nothing");
        // Hypixel closes and reopens the menu with only the first click done.
        game.accept(new Facts.MenuClosed(1));
        now = now.plusMillis(150);
        open();
        contents(1);
        assertEquals(green, overlay(12));
        contents(2);
        assertEquals(green, overlay(12));
        assertEquals(1, opened.size());
        assertTrue(resets.isEmpty());
        // The second click never arrives.
        click(12);
        assertEquals(green, overlay(13));
        now = now.plusMillis(TermClicks.WAIT);
        game.ticks(2);
        assertEquals(green, overlay(12));
        // Four predicted clicks are no solved terminal until the server says so.
        click(12);
        click(13);
        assertEquals(0L, values.get(LEFT).orElseThrow());
        assertTrue(cleared.isEmpty());
        contents(4);
        assertEquals(1, cleared.size());
        // The next one, straight after.
        game.accept(new Facts.MenuClosed(1));
        now = now.plusSeconds(1);
        open();
        contents(0);
        assertEquals(green, overlay(10));
        assertEquals(2, opened.size());
        settings.set(INSTANT, false);
        click(10);
        assertEquals(green, overlay(10));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    /** The items arrive from the top: some menus in our live recordings show half filled for one tick. */
    private void framed(int slots, int done) {
        var items = new ArrayList<SlotItem>();
        for (int i = 0; i < slots; i++) {
            boolean pane = (i / 9 == 1 || i / 9 == 2) && i % 9 > 0 && i % 9 < 8;
            // 14 comes first, 1 last.
            int number = pane ? i / 9 == 1 ? 24 - i : 26 - i : 1;
            items.add(new SlotItem(i, "minecraft:" + (!pane ? "black" : number <= done ? "lime" : "red")
                    + "_stained_glass_pane", null, number, GameText.of(""), List.of()));
        }
        game.accept(new Facts.MenuContents(1, items));
    }

    @Test
    void aHalfFilledScreenIsNeitherSolvedNorReset() {
        open();
        framed(20, 9);
        framed(36, 9);
        game.accept(new Facts.MenuClosed(1));
        now = now.plusMillis(50);
        open();
        framed(12, 10);
        framed(36, 10);
        assertEquals(List.of(Map.of("terminal", "order", "left", 5L, "total", 14L)), opened);
        assertEquals(List.of(), resets);
        assertEquals(List.of(), cleared);
        framed(36, 14);
        assertEquals(1, cleared.size());
    }
}
