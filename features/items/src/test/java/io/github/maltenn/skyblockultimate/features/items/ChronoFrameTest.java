package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.ChronoColor.*;
import static io.github.maltenn.skyblockultimate.features.items.ChronoFrame.Phase.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.*;
import org.junit.jupiter.api.Test;

class ChronoFrameTest {
    static Menu menu(MenuItem... items) {
        return new Menu("unknown", "Chronomatron (High)", Optional.empty(), 54, List.of(items));
    }

    static MenuItem item(int slot, String id, String name, boolean glint, String... lore) {
        return new MenuItem(slot, "minecraft:" + id, Optional.empty(), 1, name, List.of(lore), glint);
    }

    @Test void anySlotAndEitherSignal() {
        var frame = ChronoFrame.read(menu(item(51, "clock", "Timer: 10s", false),
                item(33, "paper", "Round: 2", false), item(1, "red_stained_glass", "A", true),
                item(2, "red_terracotta", "A", false), item(3, "lime_terracotta", "B", true),
                item(4, "pink_stained_glass", "C", true), item(5, "blue_terracotta", "D", false),
                item(6, "yellow_stained_glass", "E", false)));
        assertEquals(REPEAT, frame.phase());
        assertEquals(2, frame.round().orElseThrow());
        assertEquals(10, frame.seconds().orElseThrow());
        assertEquals(Set.of(RED, LIME, PINK, BLUE), frame.lit());
        assertEquals(NONE, ChronoFrame.read(menu()).phase());
        assertEquals(WATCH, ChronoFrame.read(menu(item(0, "clock", "Remember the pattern!", false))).phase());
    }
}
