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
        return ores.change(new BlockChanged(from, to, p, at), feet, 16);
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
            ores.change(new BlockChanged(YOUNG_BLOCK, TIMITE_BLOCK, p.add(i, 0, 0), 0), feet, 32);
        assertEquals(32, ores.size());
        var shown = ores.warnings(25000, 31000, 6, feet, 32, true);
        assertEquals(32, shown.size());
        assertTrue(shown.stream().allMatch(w -> w.position().x() < 32));
        ores.clear();
        ores.change(new BlockChanged(YOUNG_BLOCK, TIMITE_BLOCK, p.add(17, 0, 0), 0), feet, 16);
        assertEquals(0, ores.size());
        change(YOUNG_BLOCK, TIMITE_BLOCK, 0);
        change(TIMITE_BLOCK, OBSOLITE_BLOCK, 2000);
        assertTrue(ores.warnings(27000, 31000, 6, feet, 16, false).isEmpty());
        assertEquals(6, ores.warnings(27000, 31000, 6, feet, 16, true).getFirst().seconds());
    }
}
