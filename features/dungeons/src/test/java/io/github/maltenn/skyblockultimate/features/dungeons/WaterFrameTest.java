package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.WaterBoard.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class WaterFrameTest {
    private static BlockSeen lever(Vec3 p) {
        return new BlockSeen("minecraft:lever", p, BlockSeen.Holder.PLACED, OptionalInt.empty());
    }

    @Test void rotationsAndDistractors() {
        for (int[] dir : new int[][]{{0,1},{1,0},{0,-1},{-1,0}}) {
            var origin = new Vec3(-60, 7, 80);
            var blocks = new ArrayList<BlockSeen>();
            for (int[] pair : new int[][]{{20,10},{20,15},{20,20},{10,20},{10,15},{10,10},{15,5}}) {
                blocks.add(lever(origin.add(pair[0]*dir[1]+pair[1]*dir[0], pair[1]==5 ? 60 : 61,
                        pair[1]*dir[1]-pair[0]*dir[0])));
            }
            blocks.add(lever(blocks.getFirst().position().add(20, 0, 0)));
            var frame = WaterFrame.find(blocks).orElseThrow();
            assertEquals(new WaterFrame(origin, dir[0], dir[1]), frame);
            assertEquals(68, frame.height());
            for (int i = 0; i < 7; i++) assertEquals(blocks.get(i).position(), frame.lever(i));
            blocks.add(lever(frame.at(14, 61, 13)));
            assertTrue(WaterFrame.find(blocks).isEmpty());
            blocks.removeLast();
            blocks.removeFirst();
            assertTrue(WaterFrame.find(blocks).isEmpty());
            for (int i = 0; i < 2; i++) blocks.removeFirst();
            for (int z : new int[]{10, 15, 20}) blocks.add(lever(frame.at(19, 61, z)));
            assertTrue(WaterFrame.find(blocks).isEmpty());
        }
    }
}
