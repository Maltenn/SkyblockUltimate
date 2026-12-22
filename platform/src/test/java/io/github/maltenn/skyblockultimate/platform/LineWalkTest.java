package io.github.maltenn.skyblockultimate.platform;

import static io.github.maltenn.skyblockultimate.platform.FaceWalk.Cell.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.BlockLine;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class LineWalkTest {
    private static final Vec3 EYES = new Vec3(.5, 2.6, 3);
    private static final Vec3 START = new Vec3(0, 0, 0);

    private static BlockLine walk(String side, boolean sneaking, FaceWalk.Lookup world, FaceWalk.Sight sight) {
        return LineWalk.read(EYES, "dirt", START, side, "north", sneaking, 96, world, sight, List.of()).orElseThrow();
    }

    private static List<Vec3> north(int y, int count) {
        return java.util.stream.IntStream.range(0, count).mapToObj(i -> new Vec3(0, y, -i)).toList();
    }

    @Test
    void placesTheWayYouLookUntilTheFirstBlock() {
        FaceWalk.Lookup world = p -> p.z() == -4 ? OTHER : AIR;
        var line = walk("up", false, world, end -> end.z() < -3 ? new Vec3(0, 1, -4) : null);
        assertEquals(north(1, 4), line.cells());
        assertFalse(line.collect());
        assertFalse(line.covered());
        // A plant stops nothing the eye sees through, but the cell is taken.
        assertEquals(north(1, 4), walk("up", false, world, end -> null).cells());
        assertEquals(new Vec3(0, 0, 1), walk("south", false, world, end -> null).cells().getFirst());
    }

    @Test
    void neverSaysWhatLiesBehindCover() {
        FaceWalk.Sight cover = end -> end.z() < -2 ? new Vec3(0, 1, 1) : null;
        var free = walk("up", false, p -> AIR, cover);
        var taken = walk("up", false, p -> p.z() < -2 ? OTHER : AIR, cover);
        assertEquals(free, taken);
        assertEquals(north(1, 3), free.cells());
        assertTrue(free.covered());
    }

    @Test
    void collectsVisibleBlocksOfTheSameKind() {
        FaceWalk.Lookup row = p -> p.y() == 0 && p.z() > -5 ? SAME : p.y() == 0 ? OTHER : AIR;
        var floor = walk("up", true, row, end -> null);
        assertEquals(north(0, 5), floor.cells());
        assertTrue(floor.collect());
        assertFalse(floor.covered());
        assertEquals(5, walk("south", true, row, end -> null).cells().size()); // away from the aimed side
        assertEquals(new Vec3(1, 0, 0), walk("west", true, p -> SAME, end -> null).cells().get(1));
    }

    @Test
    void aWallShowsOnlyItsFrontBlock() {
        FaceWalk.Sight front = end -> end.z() > 1 ? null : new Vec3(0, 1, 0);
        var thick = walk("south", true, p -> SAME, front);
        assertEquals(List.of(START), thick.cells());
        assertTrue(thick.covered());
        assertEquals(thick, walk("south", true, p -> p.z() == 0 ? SAME : AIR, front));
    }

    @Test
    void limitsUnloadedAndNothing() {
        assertEquals(96, LineWalk.read(EYES, "dirt", START, "up", "east", false, 500, p -> AIR, end -> null, List.of())
                .orElseThrow().cells().size());
        assertTrue(walk("up", false, p -> p.z() < -1 ? UNLOADED : AIR, end -> null).covered());
        assertTrue(LineWalk.read(EYES, "dirt", START, "up", "east", false, 96, p -> OTHER, end -> null, List.of()).isEmpty());
    }
}
