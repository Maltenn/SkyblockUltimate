package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class ShaftEntranceTest {
    private static final Vec3 ORIGIN = new Vec3(0, 80, 0);

    @Test
    void yawBoundariesAndRightHandOffsets() {
        check(0, ShaftEntrance.Facing.SOUTH, -2, 7);
        check(-45, ShaftEntrance.Facing.SOUTH, -2, 7);
        check(45, ShaftEntrance.Facing.WEST, -7, -2);
        check(90, ShaftEntrance.Facing.WEST, -7, -2);
        check(180, ShaftEntrance.Facing.NORTH, 2, -7);
        check(-90, ShaftEntrance.Facing.EAST, 7, 2);
    }

    private void check(double yaw, ShaftEntrance.Facing facing, int x, int z) {
        var exit = ShaftEntrance.exit(ORIGIN, yaw);
        assertEquals(facing, exit.facing());
        assertEquals(new ShaftEntrance.Ladder(new Vec3(x, 65, z), false), ShaftEntrance.ladderGuess(exit));
    }

    private BlockSeen block(int x, int y) {
        return new BlockSeen("minecraft:ladder", new Vec3(x, y, 0), BlockSeen.Holder.PLACED, OptionalInt.empty());
    }

    @Test
    void followsBottomOnlyDownTheConfirmedColumn() {
        var guess = new ShaftEntrance.Ladder(ORIGIN, false);
        var bottom = ShaftEntrance.refine(guess, List.of(block(5, 1), block(2, 65), block(2, 61),
                new BlockSeen("minecraft:ladder", new Vec3(0, 2, 0), BlockSeen.Holder.WORN, OptionalInt.of(1))));
        assertEquals(new ShaftEntrance.Ladder(new Vec3(2, 61, 0), true), bottom);
        assertSame(bottom, ShaftEntrance.refine(bottom, List.of(block(2, 65), block(3, 1))));
        assertEquals(60, ShaftEntrance.refine(bottom, List.of(block(2, 60))).position().y());
    }
}
