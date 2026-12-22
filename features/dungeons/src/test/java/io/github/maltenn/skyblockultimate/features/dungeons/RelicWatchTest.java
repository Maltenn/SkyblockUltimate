package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.RelicKind.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class RelicWatchTest {
    static final InventorySnapshot EMPTY = new InventorySnapshot(Map.of());
    private final RelicWatch watch = new RelicWatch();
    private final TickClock clock = new TickClock();

    static InventorySnapshot carry(int slot, String id) {
        var item = new SkyblockItem(id, Optional.empty(), "", List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
        return new InventorySnapshot(Map.of(slot, item));
    }

    @Test
    void mappingAndReplacement() {
        assertNull(watch.inventory("", carry(8, "MINOS_RELIC"), 0));
        assertNull(watch.current());
        check("GREEN", GREEN, 49, 44, 100);
        check("PURPLE", PURPLE, 54, 41, 200);
        check("BLUE", BLUE, 59, 44, 300);
        check("ORANGE", ORANGE, 57, 42, 400);
        check("RED", RED, 51, 42, 500);
        watch.inventory("M7", carry(8, RED.item), 600);
        assertEquals(500, watch.current().start());
        assertNull(watch.inventory("M7", EMPTY, 700));
        assertNull(watch.current());
    }

    private void check(String name, RelicKind kind, int x, int z, long now) {
        assertNull(watch.inventory("", carry(23, name + "_KING_RELIC"), now));
        assertEquals(new RelicWatch.Carry(kind, now, false), watch.current());
        assertEquals(new Vec3(x, 7, z), kind.block.min());
    }

    @Test
    void partialThenAnotherPlacement() {
        watch.inventory("M7", carry(8, RED.item), 100);
        assertTrue(watch.current().partial());
        watch.use(new BlockUsed("minecraft:cauldron", RED.block.min(), 900), clock);
        assertNull(watch.inventory("M7", carry(4, RED.item), 1500));
        var first = watch.inventory("M7", carry(8, ORANGE.item), 2900);
        assertEquals(800, first.millis());
        assertTrue(first.carry().partial());
        assertFalse(watch.current().partial());
        watch.use(new BlockUsed("minecraft:anvil", ORANGE.block.min(), 4100), clock);
        assertEquals(1200, watch.inventory("M7", EMPTY, 4200).millis());
    }

    @Test
    void onlyMatchingBlockAndCorner() {
        var p = RED.block.min();
        assertNotNull(tryUse("minecraft:water_cauldron", p.add(1, -1, 1)));
        assertNull(tryUse("minecraft:cauldron", p.add(0, 0, -2)));
        assertNull(tryUse("minecraft:cauldron", GREEN.block.min()));
        assertNull(tryUse("minecraft:stone", p));
        assertNull(tryUse("other:water_cauldron", p));
    }

    private RelicWatch.Placement tryUse(String block, Vec3 p) {
        watch.inventory("M7", carry(8, RED.item), 0);
        watch.use(new BlockUsed(block, p, 500), clock);
        return watch.inventory("M7", EMPTY, 501);
    }

    @Test
    void rejectedClickExpires() {
        var red = carry(8, RED.item);
        watch.inventory("M7", red, 0);
        watch.use(new BlockUsed("minecraft:cauldron", RED.block.min(), 500), clock);
        assertNull(watch.inventory("M7", red, 2501));
        assertEquals(RED, watch.current().kind());
        assertNull(watch.inventory("M7", EMPTY, 2600));
        assertNull(watch.current());
    }
}
