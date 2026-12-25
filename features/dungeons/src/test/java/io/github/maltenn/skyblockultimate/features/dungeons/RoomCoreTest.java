package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class RoomCoreTest {
    @Test void exactText() {
        var ids = new ArrayList<>(Collections.nCopies(129, "minecraft:air"));
        assertTrue(RoomCore.read(ids).isEmpty());
        ids.set(1, "minecraft:gold_block");
        ids.set(2, "minecraft:stone");
        ids.set(3, "minecraft:chest");
        ids.set(4, "minecraft:oak_planks");
        ids.set(5, "minecraft:trapped_chest");
        ids.set(6, "minecraft:gold_block");
        ids.set(70, "minecraft:bedrock");
        ids.set(71, "minecraft:bedrock");
        ids.set(90, "minecraft:stone");
        String expected = "00Block{minecraft:stone}Block{minecraft:gold_block}"
                + "Block{minecraft:air}".repeat(63) + "Block{minecraft:bedrock}".repeat(2) + "0".repeat(57);
        assertEquals(new RoomCore.Core(expected.hashCode(), 138), RoomCore.read(ids).orElseThrow());
    }

    @Test void aRoofAboveTheColumnIsTheTallRooms() {
        assertEquals(159, RoomCore.read(Collections.nCopies(129, "minecraft:stone")).orElseThrow().top());
    }

    @Test void airAt69IsStillPartOfRoom() {
        var ids = new ArrayList<>(Collections.nCopies(129, "minecraft:air"));
        ids.set(69, "minecraft:bedrock");
        ids.set(70, "minecraft:bedrock");
        String expected = "0".repeat(69) + "Block{minecraft:bedrock}".repeat(2) + "Block{minecraft:air}".repeat(58);
        assertEquals(expected.hashCode(), RoomCore.read(ids).orElseThrow().hash());
    }
}
