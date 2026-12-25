package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.RoomBlocks.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.GroundBlocks;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RoomWalkTest {
    private static final int TOP = 90;
    private final RoomBlocks room = new RoomBlocks(Set.of(0), TOP);

    /** Blocks to go, infinite without a way. */
    private double cost(RoomWalk walk, Vec3 feet, String kind, Vec3 block) {
        var flood = walk.new Flood(false, walk.beside(kind, block));
        while (!flood.done()) flood.run(500);
        return flood.cost(walk.under(feet));
    }

    private List<Vec3> way(RoomWalk walk, Vec3 feet, Vec3 block) {
        var flood = walk.new Flood(false, walk.beside("chest", block));
        while (!flood.done()) flood.run(500);
        var way = flood.way(walk.under(feet));
        for (int i = 1; i < way.size(); i++) assertTrue(room.clear(way.get(i - 1), way.get(i)), "through a wall: " + way);
        return way;
    }

    @Test void straightOverOpenFloorAndAroundAWall() {
        assertEquals(2, way(room.walk(TOP), at(3.5, 70, 15.5), at(27, 70, 15)).size());
        room.fill(15, 70, 1, 15, 89, 24, WALL);
        var walk = room.walk(TOP);
        var way = way(walk, at(3.5, 70, 5.5), at(27, 70, 5));
        assertTrue(way.size() >= 3 && way.size() <= 6, way.toString());
        assertTrue(way.stream().anyMatch(p -> p.z() > -176), way.toString());
        assertEquals(45, cost(walk, at(3.5, 70, 5.5), "chest", at(27, 70, 5)), 6);
    }

    @Test void aClosedWallIsNoWayAndTheClosestPlaceIsBesideIt() {
        room.fill(15, 70, 1, 15, 89, 29, WALL);
        var walk = room.walk(TOP);
        assertTrue(Double.isInfinite(cost(walk, at(3.5, 70, 5.5), "chest", at(27, 70, 5))));
        var around = walk.new Flood(true, List.of(new int[] {walk.under(at(3.5, 70, 25.5)), 0}));
        while (!around.done()) around.run(500);
        assertEquals(at(14.5, 70, 5.5), walk.position(around.closest(at(27, 70, 5))));
        // A chest set into the wall itself is taken from both sides.
        room.put(-185, 70, -195, 14);
        assertFalse(Double.isInfinite(cost(room.walk(TOP), at(3.5, 70, 5.5), "chest", at(15, 70, 5))));
    }

    @Test void stairsSlabsJumpsAndDrops() {
        // A platform five blocks up, first without a way up.
        room.fill(20, 74, 1, 29, 74, 29, WALL);
        assertTrue(Double.isInfinite(cost(room.walk(TOP), at(3.5, 70, 15.5), "chest", at(27, 75, 15))));
        for (int i = 0; i < 5; i++) room.fill(15 + i, 70, 15, 15 + i, 70 + i, 15, WALL);
        var walk = room.walk(TOP);
        assertEquals(24, cost(walk, at(3.5, 70, 15.5), "chest", at(27, 75, 15)), 4);
        way(walk, at(3.5, 70, 15.5), at(27, 75, 15));
        // Down is a drop at the edge, not back over the stairs.
        assertEquals(6, cost(walk, at(21.5, 75, 5.5), "chest", at(14, 70, 5)), 2);
        // Two blocks at once are too high, two slabs are not.
        room.fill(15, 70, 15, 19, 74, 15, 0).fill(1, 70, 25, 29, 71, 25, WALL);
        assertTrue(Double.isInfinite(cost(room.walk(TOP), at(3.5, 70, 15.5), "item", at(3, 70, 28))));
        room.put(-190, 70, -176, 8);
        room.put(-190, 70, -175, 16);
        room.put(-190, 71, -175, 8);
        assertTrue(cost(room.walk(TOP), at(3.5, 70, 15.5), "item", at(3, 70, 28)) < 30);
    }

    @Test void gapsLaddersWaterAndLava() {
        // A pit across the room.
        room.fill(12, 60, 1, 14, 69, 29, 0).fill(12, 59, 1, 14, 59, 29, WALL);
        assertEquals(20, cost(room.walk(TOP), at(5.5, 70, 15.5), "item", at(23, 70, 15)), 3);
        room.fill(12, 60, 1, 17, 69, 29, 0).fill(12, 59, 1, 17, 59, 29, WALL);
        assertTrue(Double.isInfinite(cost(room.walk(TOP), at(5.5, 70, 15.5), "item", at(23, 70, 15))), "six blocks are too far");
        room.fill(17, 60, 15, 17, 69, 15, GroundBlocks.LADDER);
        assertFalse(Double.isInfinite(cost(room.walk(TOP), at(5.5, 70, 15.5), "item", at(23, 70, 15))));
        room.fill(17, 60, 15, 17, 69, 15, 0).fill(12, 60, 1, 17, 69, 29, GroundBlocks.WATER);
        assertFalse(Double.isInfinite(cost(room.walk(TOP), at(5.5, 70, 15.5), "item", at(23, 70, 15))));
        room.fill(12, 60, 1, 17, 69, 29, GroundBlocks.LAVA);
        assertTrue(Double.isInfinite(cost(room.walk(TOP), at(5.5, 70, 15.5), "item", at(23, 70, 15))));
    }

    @Test void noRunUpUnderALowCeilingAndNoSqueezingThroughCorners() {
        room.fill(12, 60, 1, 14, 69, 29, 0).fill(12, 59, 1, 14, 59, 29, WALL).fill(1, 72, 1, 29, 72, 29, WALL);
        assertTrue(Double.isInfinite(cost(room.walk(TOP), at(5.5, 70, 15.5), "item", at(23, 70, 15))));
        room.fill(12, 69, 1, 14, 69, 29, WALL);
        assertFalse(Double.isInfinite(cost(room.walk(TOP), at(5.5, 70, 15.5), "item", at(23, 70, 15))));
        // Two walls that only touch at a corner.
        room.fill(12, 70, 1, 12, 71, 14, WALL).fill(13, 70, 15, 13, 71, 29, WALL);
        assertTrue(Double.isInfinite(cost(room.walk(TOP), at(5.5, 70, 15.5), "item", at(23, 70, 15))));
    }

    @Test void onlyTheColumnsOfTheRoom() {
        // An L of three cells: 0, 1 and 6.
        var cells = Set.of(0, 1, 6);
        assertTrue(RoomWalk.belongs(-169, -190, cells), "between two cells of the room");
        assertTrue(RoomWalk.belongs(-190, -169, cells));
        assertFalse(RoomWalk.belongs(-169, -169, cells), "the inner corner");
        assertFalse(RoomWalk.belongs(-150, -150, cells));
        assertFalse(RoomWalk.belongs(-137, -190, cells), "a door to the next room");
        var big = new RoomBlocks(cells, TOP);
        var walk = big.walk(TOP);
        assertTrue(walk.under(at(31.5, 70, 10.5)) >= 0);
        assertEquals(-1, walk.under(at(50.5, 70, 50.5)));
        assertTrue(cost(walk, at(50.5, 70, 10.5), "chest", at(10, 70, 50)) < 60);
    }

    @Test void onAnEdgeAndInTheAir() {
        room.fill(10, 70, 10, 10, 75, 10, WALL);
        var walk = room.walk(TOP);
        assertEquals(at(10.5, 76, 10.5), walk.position(walk.under(at(11.2, 76, 10.5))), "over the edge");
        assertEquals(at(11.5, 70, 10.5), walk.position(walk.under(at(11.2, 74, 10.5))), "falling past it");
        assertEquals(at(3.5, 70, 3.5), walk.position(walk.under(at(3.5, 71.2, 3.5))), "a jump");
    }
}
