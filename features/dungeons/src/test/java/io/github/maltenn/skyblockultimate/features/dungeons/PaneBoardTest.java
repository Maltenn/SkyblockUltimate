package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PaneBoardTest {
    private MenuItem pane(int slot, String colour) {
        return new MenuItem(slot, "minecraft:" + colour + "_stained_glass_pane", Optional.empty(),
                1, "", List.of(), false);
    }

    @Test
    void readsOnlyInnerPanesInSlotOrder() {
        for (int size : List.of(45, 54)) {
            int last = size - 11;
            var menu = new Menu(Menu.UNKNOWN, "Correct all the panes!", Optional.empty(), size, List.of(
                    pane(last, "lime"), pane(1, "red"), pane(9, "red"), pane(17, "red"), pane(size - 2, "lime"),
                    pane(11, "black"), pane(12, "gray"), pane(13, "green"),
                    new MenuItem(14, "minecraft:red_wool", Optional.empty(), 1, "", List.of(), false),
                    new MenuItem(15, "minecraft:red_stained_glass_pane", Optional.empty(), 0, "", List.of(), false),
                    new MenuItem(16, "minecraft:red_stained_glass_pane", Optional.empty(), 1, "", List.of(), true),
                    pane(10, "red")));
            var board = PaneBoard.read(menu).orElseThrow();
            assertEquals(List.of(new PaneBoard.Cell(10, 1, 1, false), new PaneBoard.Cell(16, 1, 7, true),
                    new PaneBoard.Cell(last, size / 9 - 2, 7, true)), board.cells());
            assertEquals(1, board.unlit());
            assertEquals(2, board.lit());
            assertEquals(3, board.total());
        }
    }

    @Test
    void rejectsOtherMenusAndEmptyBoards() {
        assertTrue(PaneBoard.read(new Menu(Menu.UNKNOWN, "Chest", Optional.empty(), 45,
                List.of(pane(10, "red")))).isEmpty());
        assertTrue(PaneBoard.read(new Menu(Menu.UNKNOWN, "Correct all the panes!", Optional.empty(), 45,
                List.of(pane(10, "blue")))).isEmpty());
    }
}
