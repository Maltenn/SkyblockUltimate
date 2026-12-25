package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.world.TimiteSignals.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

class TimiteOresTest {
    private final TimiteOres ores = new TimiteOres();
    private final Vec3 p = new Vec3(0, 0, 0), feet = p.add(.5, .5, .5);

    private long change(String from, String to, long at) {
        return ores.change(new BlockChanged(from, to, p, at), feet);
    }

    @Test
    void onlyRealTransitionsTeachExpiry() {
        var clock = new TimiteClock();
        change("minecraft:air", TIMITE_BLOCK, 0);
        assertEquals(0, ores.size());
        change(YOUNG_BLOCK, TIMITE_BLOCK, 0);
        clock.expired(change(TIMITE_BLOCK, YOUNG_BLOCK, 28000));
        assertEquals(0, ores.size());
        assertEquals(28000, clock.expiry());
        change(YOUNG_BLOCK, TIMITE_BLOCK, 30000);
        assertTrue(ores.warnings(51999, clock.expiry(), 6, feet, 16, true).isEmpty());
        assertEquals(6, ores.warnings(52000, clock.expiry(), 6, feet, 16, true).getFirst().seconds());
        assertEquals(0, change(TIMITE_BLOCK, "minecraft:air", 53000));
        assertEquals(0, ores.size());
    }

    @Test
    void nearestAndTool() {
        for (int i = 33; i >= 0; i--)
            ores.change(new BlockChanged(YOUNG_BLOCK, TIMITE_BLOCK, p.add(i, 0, 0), 0), feet);
        assertEquals(34, ores.size());
        var shown = ores.warnings(25000, 31000, 6, feet, 32, true);
        assertEquals(33, shown.size());
        assertTrue(shown.stream().allMatch(w -> w.position().x() <= 32));
        ores.clear();
        ores.change(new BlockChanged(YOUNG_BLOCK, TIMITE_BLOCK, p.add(17, 0, 0), 0), feet);
        // Out of reach now, but its time runs on for when you come back.
        assertTrue(ores.warnings(27000, 31000, 6, feet, 16, true).isEmpty());
        assertEquals(4, ores.warnings(27000, 31000, 6, p.add(10, 0, 0), 16, true).getFirst().seconds());
        ores.change(new BlockChanged(YOUNG_BLOCK, TIMITE_BLOCK, p.add(60, 0, 0), 0), feet);
        assertEquals(1, ores.size());
        ores.clear();
        change(YOUNG_BLOCK, TIMITE_BLOCK, 0);
        change(TIMITE_BLOCK, OBSOLITE_BLOCK, 2000);
        assertTrue(ores.warnings(27000, 31000, 6, feet, 16, false).isEmpty());
        assertEquals(6, ores.warnings(27000, 31000, 6, feet, 16, true).getFirst().seconds());
    }

    @Test
    void anOreThatStoodThereHasAnUpperLimitAndTeachesNothing() {
        ores.seen(List.of(new VisibleBlock(TIMITE_BLOCK, p, 0, 0)), 1000);
        ores.seen(List.of(new VisibleBlock(TIMITE_BLOCK, p, 0, 0)), 9000);
        assertEquals(1, ores.size());
        assertEquals("<6s", ores.warnings(26000, 31000, 6, feet, 16, true).getFirst().text());
        // Still there long after: no second countdown.
        assertTrue(ores.warnings(90000, 31000, 6, feet, 16, true).isEmpty());
        ores.seen(List.of(new VisibleBlock(TIMITE_BLOCK, p, 0, 0)), 90000);
        assertTrue(ores.warnings(116000, 31000, 6, feet, 16, true).isEmpty());
        assertEquals(0, change(TIMITE_BLOCK, YOUNG_BLOCK, 117000));
        assertEquals(0, ores.size());
        change(YOUNG_BLOCK, TIMITE_BLOCK, 120000);
        assertEquals("6s", ores.warnings(145000, 31000, 6, feet, 16, true).getFirst().text());
    }
}
