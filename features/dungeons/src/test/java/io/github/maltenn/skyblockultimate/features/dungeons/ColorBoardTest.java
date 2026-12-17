package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ColorBoardTest {
    private MenuItem item(int slot, String id, int count, boolean glint) {
        return new MenuItem(slot, "minecraft:" + id, Optional.empty(), count, "Black", List.of(), glint);
    }

    @Test
    void excludesBorderAndReadsEachTitleAgain() {
        var items = List.of(item(1, "black_stained_glass_pane", 1, false), item(9, "black_wool", 1, true),
                item(17, "black_wool", 1, false), item(40, "black_stained_glass_pane", 1, false),
                item(10, "black_wool", 1, false), item(11, "ink_sac", 1, true),
                item(12, "light_gray_dye", 1, false), item(13, "stone", 1, false), item(14, "ink_sac", 0, false));
        var black = new Menu(Menu.UNKNOWN, "Select all the BLACK items!", Optional.empty(), 45, items);
        var silver = new Menu(Menu.UNKNOWN, "Select all the SILVER items!", Optional.empty(), 45, items);
        assertEquals(new ColorBoard.Board("black", List.of(10), List.of(11), List.of(12), 1),
                ColorBoard.read(black).orElseThrow());
        assertEquals(new ColorBoard.Board("light_gray", List.of(12), List.of(11), List.of(10), 1),
                ColorBoard.read(silver).orElseThrow());
    }

    @Test
    void requiresKnownTitleAndReadableContents() {
        for (String title : List.of("Chest", "Select all the GOLD items!")) {
            assertTrue(ColorBoard.read(new Menu(Menu.UNKNOWN, title, Optional.empty(), 54,
                    List.of(item(10, "red_wool", 1, false)))).isEmpty());
        }
        assertTrue(ColorBoard.read(new Menu(Menu.UNKNOWN, "Select all the RED items!", Optional.empty(), 54,
                List.of(item(10, "stone", 1, false)))).isEmpty());
    }
}
