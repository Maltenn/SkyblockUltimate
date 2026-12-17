package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class OrderBoardTest {
    private static MenuItem red(int slot, int number) {
        return item(slot, number, "red_stained_glass_pane", false);
    }

    private static MenuItem item(int slot, int number, String id, boolean glint) {
        return new MenuItem(slot, "minecraft:" + id, Optional.empty(), number, "", List.of(), glint);
    }

    private static Menu menu(int size, MenuItem... items) {
        return new Menu(Menu.UNKNOWN, "Click in order!", Optional.empty(), size, List.of(items));
    }

    private static Menu shuffled(int total, int done) {
        int[] slots = {23, 10, 21, 13, 14, 19, 20, 12, 16, 25, 24, 11, 22, 15};
        return menu(36, IntStream.rangeClosed(1, total).mapToObj(n -> n <= done
                ? item(slots[n - 1], n, "lime_stained_glass_pane", false)
                : red(slots[n - 1], n)).toArray(MenuItem[]::new));
    }

    @Test
    void readsNumbersAndProgressAtAnyLength() {
        var menu = shuffled(14, 0);
        var board = OrderBoard.read(menu, 2).orElseThrow();
        assertTrue(board.clear());
        assertEquals(OptionalInt.of(1), board.next());
        assertEquals(List.of(23), board.nextSlots());
        assertEquals(List.of(10, 21), board.followingSlots());
        assertTrue(OrderBoard.read(menu, 0).orElseThrow().followingSlots().isEmpty());
        board = OrderBoard.read(shuffled(14, 3), 2).orElseThrow();
        assertEquals(OptionalInt.of(4), board.next());
        assertEquals(3, board.done());
        assertEquals(11, board.left());
        assertEquals(10, OrderBoard.read(shuffled(10, 0), 2).orElseThrow().total());
        assertTrue(OrderBoard.read(shuffled(10, 10), 2).orElseThrow().next().isEmpty());
        assertTrue(OrderBoard.read(menu(36), 2).isEmpty());
    }

    @Test
    void filtersByHeightColourAndStack() {
        var menu = menu(36, red(1, 1), red(9, 1), red(17, 1), red(28, 1), red(43, 1),
                item(10, 1, "red_stained_glass_pane", true), item(11, 1, "red_wool", false),
                red(12, 0), item(13, 1, "black_stained_glass_pane", true), red(14, 8));
        var board = OrderBoard.read(menu, 2).orElseThrow();
        assertEquals(2, board.total());
        assertEquals(1, board.done());
        assertEquals(OptionalInt.of(8), board.next());
        assertEquals(List.of(43), OrderBoard.read(menu(54, red(43, 5), red(46, 1)), 2)
                .orElseThrow().nextSlots());
        assertTrue(OrderBoard.read(new Menu(Menu.UNKNOWN, "Chest", Optional.empty(), 36, menu.items()), 2).isEmpty());
    }

    @Test
    void tiesAreVisibleAndConsumeOneDistinctNumber() {
        var board = OrderBoard.read(menu(36, red(15, 9), red(12, 4), red(11, 4),
                red(14, 7), red(13, 7), red(16, 10)), 2).orElseThrow();
        assertFalse(board.clear());
        assertEquals(List.of(11, 12), board.nextSlots());
        assertEquals(List.of(13, 14, 15), board.followingSlots());
    }
}
