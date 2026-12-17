package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ColorCycleTest {
    @Test
    void wrapAndDirection() {
        assertEquals(new ColorCycle.Plan(3, Map.of(10, 0, 11, 0), 0), ColorCycle.plan(Map.of(10, 3, 11, 3), true));
        var steps = Map.of(10, 4, 11, 0, 12, 1);
        assertEquals(new ColorCycle.Plan(0, Map.of(10, 1, 11, 0, 12, -1), 2), ColorCycle.plan(steps, true));
        assertEquals(new ColorCycle.Plan(1, Map.of(10, 2, 11, 1, 12, 0), 3), ColorCycle.plan(steps, false));
    }

    @Test
    void beatsMostCommonAndBreaksTies() {
        var plan = ColorCycle.plan(Map.of(10, 0, 11, 0, 12, 0, 13, 3, 14, 3, 15, 4, 16, 4), true);
        assertEquals("blue", plan.colour());
        assertEquals(5, plan.total());
        assertEquals(2, ColorCycle.plan(Map.of(10, 0, 11, 1, 12, 2, 13, 2), true).target());
        assertEquals(0, ColorCycle.plan(Map.of(10, 4, 11, 0), true).target());
    }

    private MenuItem item(int slot, String id) {
        return new MenuItem(slot, "minecraft:" + id, Optional.empty(), 1, "", List.of(), false);
    }

    @Test
    void countsOnlyInnerCyclePanes() {
        String title = "Change all to same color!";
        var items = List.of(item(0, "red_stained_glass_pane"), item(10, "lime_stained_glass_pane"),
                item(11, "red_wool"), item(12, "green_stained_glass_pane"), item(13, "blue_stained_glass_pane"));
        assertEquals(new SameColorBoard.Board(Map.of(12, 3, 13, 4), 1),
                SameColorBoard.read(new Menu(Menu.UNKNOWN, title, Optional.empty(), 54, items)).orElseThrow());
        assertTrue(SameColorBoard.read(new Menu(Menu.UNKNOWN, "Chest", Optional.empty(), 54, items)).isEmpty());
        assertTrue(SameColorBoard.read(new Menu(Menu.UNKNOWN, title, Optional.empty(), 54,
                items.subList(0, 3))).isEmpty());
    }
}
