package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.WaterBoard.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class WaterBoardTest {
    static final WaterFrame FRAME = new WaterFrame(new Vec3(0,0,0), 0, 1);
    static final String AIR = "minecraft:air";

    static BlockArea grid(boolean extended, boolean running) {
        var cells = new ArrayList<>(Collections.nCopies(2 * SIZE, "minecraft:stone_bricks"));
        for (int i : new int[]{1,4,9,13,17}) cells.set(i, AIR);
        for (int i = 9; i <= ENTRY; i += WIDTH) cells.set(i, AIR);
        cells.set(ENTRY - WIDTH, extended ? WaterFrame.IDS.get(1) : AIR);
        cells.set(ENTRY - WIDTH + SIZE, extended ? AIR : WaterFrame.IDS.get(1));
        if (running) cells.set(ENTRY, "minecraft:water");
        cells.set(SIZE + 1, "minecraft:red_wool");
        return new BlockArea(FRAME.cell(0,0), 19,24,2,cells);
    }

    static BlockArea doors() {
        var ids = new ArrayList<>(Collections.nCopies(10, AIR));
        ids.set(5, "minecraft:stone");
        return new BlockArea(FRAME.at(15,56,15), 1,2,5,ids);
    }

    @Test void unknownWallsWaterAndBothPlanes() {
        for (boolean extended : List.of(true, false)) {
            var b = WaterBoard.read(FRAME, grid(extended,true), doors(), new WaterOutlets()).orElseThrow();
            assertEquals(WATER, b.cells[ENTRY]);
            assertEquals(OPEN, b.cells[9]);
            assertEquals(WALL, b.cells[0]);
            assertEquals(1, b.cells[ENTRY - WIDTH]);
            assertEquals(extended ? 2 : 0, b.extended);
            assertEquals(4, b.closed);
            assertEquals(1, b.outlets[4]);
            assertEquals(9, b.outlets[2]);
            assertFalse(b.exact);
        }
    }
}
