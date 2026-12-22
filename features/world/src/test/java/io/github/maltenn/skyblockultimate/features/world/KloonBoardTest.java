package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.*;
import org.junit.jupiter.api.Test;

class KloonBoardTest {
    private MenuItem item(int index, String name) {
        return new MenuItem(index, "minecraft:stone", Optional.empty(), 1, name, List.of());
    }

    private Menu menu(int slots, List<MenuItem> items) {
        return new Menu("unknown", "Hacking (As seen on CSI)", Optional.empty(), slots, items);
    }

    private KloonBoard read(int bits) {
        var items = new ArrayList<MenuItem>();
        for (int i = 0; i < 5; i++) {
            items.add(item(2 + i, "  Item" + i));
            int button = 11 + i * 10;
            items.add(item(button - 2, "Item" + i + " "));
            items.add(item(button, (bits & (1 << i)) == 0 ? "Other" : "Item" + i));
        }
        return KloonBoard.read(menu(54, items));
    }

    @Test
    void followsTargetsAndOnlySignalsNewAlignments() {
        var full = read(31);
        var empty = read(0);
        var mixed = read(21);
        assertEquals(31, full.aligned());
        assertEquals(0, full.newlyAligned(null));
        assertEquals(0, empty.newlyAligned(full));
        assertEquals(21, mixed.newlyAligned(empty));
        assertEquals(0, mixed.newlyAligned(mixed));
        assertEquals(10, full.newlyAligned(mixed));
        for (int button = 11; button <= 51; button += 10) {
            assertEquals(KloonBoard.GREEN, full.marks().get(button));
            assertNull(empty.marks().get(button));
            assertEquals(KloonBoard.ACCENT, empty.marks().get(button - 2));
        }
    }

    @Test
    void missingOrBlankTargetsSkipOnlyThatRow() {
        var items = List.of(item(2, " "), item(11, " "), item(21, "A"), item(4, "B"), item(31, "B"));
        assertEquals(Map.of(31, KloonBoard.GREEN), KloonBoard.read(menu(54, items)).marks());
        assertTrue(KloonBoard.read(menu(54, List.of(item(11, "A")))).marks().isEmpty());
        assertNull(KloonBoard.read(menu(27, items)));
    }
}
