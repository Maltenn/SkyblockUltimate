package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.TempleSpots.FLOOR;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class TempleFloorTest {
    static BlockSeen glass(String colour, int x, int z) {
        return new BlockSeen("minecraft:" + colour + "_stained_glass", FLOOR.add(x, 0, z),
                BlockSeen.Holder.PLACED, OptionalInt.empty());
    }

    @Test void connectedGlassOnlyAndStableOrder() {
        var blocks = new ArrayList<BlockSeen>();
        for (int i = 0; i < 49; i++) {
            String colour = i < 20 ? "brown" : i < 24 ? "white" : i < 36 ? "red" : "pink";
            blocks.add(glass(colour, i % 7 - 3, i / 7 - 3));
        }
        blocks.add(glass("blue", 4, 4));
        blocks.add(new BlockSeen("minecraft:blue_stained_glass", FLOOR.add(0, 1, 0),
                BlockSeen.Holder.PLACED, OptionalInt.empty()));
        blocks.add(new BlockSeen("minecraft:blue_stained_glass", FLOOR.add(4, 0, 0),
                BlockSeen.Holder.WORN, OptionalInt.of(1)));
        var floor = TempleFloor.read(blocks, FLOOR, 12, null);
        assertTrue(floor.complete());
        assertEquals(49, floor.patch().size());
        assertEquals(List.of("red", "pink", "brown"), floor.order());
        assertEquals(4, floor.other());
        assertEquals(12, floor.counts().get("red"));
        assertSame(floor, TempleFloor.read(blocks, FLOOR.add(.5, 8, 0), 12, floor));
        blocks.set(0, glass("pink", -3, -3));
        assertNotSame(floor, TempleFloor.read(blocks, FLOOR, 12, floor));
    }

    @Test void needsCentreAndMarginOnEverySide() {
        var blocks = List.of(glass("red", 0, 0), glass("pink", 1, 0));
        for (int dx : List.of(-11, -10, 11, 12)) {
            assertFalse(TempleFloor.read(blocks, FLOOR.add(dx, 0, 0), 12, null).complete());
        }
        assertTrue(TempleFloor.read(blocks, FLOOR.add(-9, 0, 0), 12, null).complete());
        assertFalse(TempleFloor.read(blocks, FLOOR.add(0, 9, 0), 12, null).complete());
        assertFalse(TempleFloor.read(List.of(blocks.getLast()), FLOOR, 12, null).complete());
    }

    @Test void marksBothTiedButtonsInRingOrder() {
        var floor = TempleFloor.read(List.of(glass("pink", 0, 0), glass("brown", 1, 0),
                glass("white", 2, 0)), FLOOR, 12, null);
        assertEquals(List.of("brown", "pink"), floor.order());
        assertEquals(Set.of("pink", "brown"), floor.ties());
        assertEquals("1?", floor.label(0));
        assertEquals("2?", floor.label(1));
    }
}
