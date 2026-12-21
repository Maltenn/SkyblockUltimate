package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

class BeaconBoardTest {
    static MenuItem item(int slot, String id, String name, boolean glint, String... lore) {
        return new MenuItem(slot, "minecraft:" + id, Optional.empty(), 1, name, List.of(lore), glint);
    }

    static List<MenuItem> layout(int offset, boolean glint, String color) {
        return List.of(item(offset, "gray_stained_glass_pane", "", glint),
                item(offset + 1, "light_blue_stained_glass_pane", "", glint),
                item(offset + 9, "black_stained_glass_pane", "", glint),
                item(offset + 10, "white_stained_glass_pane", "", glint),
                item(offset + 18, "paper", "", glint, "Current color: " + color),
                item(offset + 19, "paper", "", glint, "Current speed: 3"),
                item(offset + 20, "paper", "", glint, "Current pitch: Normal"),
                item(offset + 21, "paper", "Pause", glint));
    }

    private Menu menu(String title, List<MenuItem> items) {
        return new Menu(Menu.UNKNOWN, title, Optional.empty(), 54, items);
    }

    @Test
    void shiftedFillerAndLore() {
        for (int offset : List.of(0, 9)) {
            var b = BeaconBoard.read(menu("Tune Frequency", layout(offset, false, "Red")))
                    .orElseThrow().beats().getFirst();
            assertEquals("Red", b.color());
            assertTrue(b.disagreement());
            assertEquals("Light Blue", b.target());
            assertEquals(offset + 1, b.targetSlot());
            assertEquals(offset + 10, b.ownSlot());
            assertEquals(3, b.speed());
            assertEquals("Normal", b.pitch());
            assertFalse(b.paused());
        }
    }

    @Test
    void stackedControlsUseNearestRowsAndPauseCanComeFromLore() {
        var items = new ArrayList<>(layout(0, false, "White"));
        items.addAll(layout(27, true, "Blue"));
        items.set(12, item(45, "paper", "", false, "Current color: Lime"));
        items.set(15, item(48, "paper", "Pause", true, "Resume"));
        var beats = BeaconBoard.read(menu("Upgrade Signal Strength", items)).orElseThrow().beats();
        assertEquals("White", beats.getFirst().color());
        assertEquals("Lime", beats.getLast().color());
        assertTrue(beats.getLast().paused());
    }

    @Test
    void upgradeAndMissingClues() {
        var items = new ArrayList<>(layout(0, false, "Red"));
        items.addAll(layout(27, true, "Pink"));
        var beats = BeaconBoard.read(menu("Upgrade Signal Strength", items)).orElseThrow().beats();
        assertEquals(2, beats.size());
        assertEquals(18, beats.getFirst().colorSlot());
        assertEquals(45, beats.getLast().colorSlot());
        assertEquals("Pink", beats.getLast().color());
        assertTrue(beats.getLast().glint());
        assertTrue(BeaconBoard.read(menu("Chest", items)).isEmpty());
        var partial = BeaconBoard.read(menu("Tune Frequency", items.subList(0, 4))).orElseThrow().beats().getFirst();
        assertEquals("White", partial.color());
        assertNull(partial.speed());
        assertNull(partial.pitch());
    }

    @Test
    void redClayPauseControlMeansPaused() {
        // SkyHanni ForagingBeaconSolver.kt reads the pause slot as a clay block, red while paused.
        var items = new ArrayList<>(layout(0, false, "Red"));
        items.set(7, item(21, "red_terracotta", "Unpause", false));
        var paused = BeaconBoard.read(menu("Tune Frequency", items)).orElseThrow().beats().getFirst();
        assertTrue(paused.paused());
        assertEquals(21, paused.pauseSlot());
        items.set(7, item(21, "lime_terracotta", "Unpause", false));
        var running = BeaconBoard.read(menu("Tune Frequency", items)).orElseThrow().beats().getFirst();
        assertFalse(running.paused());
        assertEquals(21, running.pauseSlot());
    }
}
