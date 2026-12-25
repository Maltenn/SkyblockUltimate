package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.SilverfishScan.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.dungeons.SilverfishBoard.Cell;
import java.util.*;
import org.junit.jupiter.api.Test;

class SilverfishScanTest {
    private final Vec3 entry = new Vec3(2, 1, -1);
    private final Cell near = new Cell(2, 0);
    private final Cell far = new Cell(2, 4);

    private BodySeen body(double y) {
        var p = new Vec3(2.5, y, 2.5);
        return new BodySeen(1, SILVERFISH, "", p, Box.around(p, .4, .3));
    }

    private Read scan(boolean available, Set<Cell> gaps, BodySeen... bodies) {
        var blocks = new ArrayList<BlockSeen>();
        for (int x = 0; x < 5; x++)
            for (int z = 0; z < 5; z++)
                blocks.add(new BlockSeen("minecraft:ice", new Vec3(x, 0, z),
                        BlockSeen.Holder.PLACED, OptionalInt.empty()));
        blocks.add(new BlockSeen("minecraft:packed_ice", new Vec3(9, 0, 0),
                BlockSeen.Holder.PLACED, OptionalInt.empty()));
        return read(blocks, p -> Optional.of(gaps.contains(SilverfishBoard.cellAt(p))
                || (p.x() > 0 && p.x() < 4 && p.z() > 0 && p.z() < 4)
                ? "minecraft:air" : "minecraft:stone"), available, List.of(bodies), entry, entry);
    }

    @Test
    void connectedIceAndWalls() {
        var b = scan(true, Set.of(near), body(1.2)).board().orElseThrow();
        assertEquals(5, b.width());
        assertEquals(10, b.free().size());
        assertEquals(Set.of(near), b.exits());
        assertTrue(b.certain());
    }

    @Test
    void exitAmbiguityAndFallback() {
        var b = scan(true, Set.of(near, far), body(1)).board().orElseThrow();
        assertEquals(Set.of(far), b.exits());
        assertFalse(b.exact());
        assertEquals("no_exit", scan(true, Set.of(), body(1)).status());
        var fallback = scan(false, Set.of(), body(1)).board().orElseThrow();
        assertFalse(fallback.obstaclesRead());
        assertEquals(25, fallback.free().size());
    }

    @Test
    void absentOrAboveFloor() {
        assertTrue(scan(true, Set.of()).board().isEmpty());
        assertTrue(scan(true, Set.of(), body(1.3)).board().isEmpty());
    }

    /** The room is read five times a second: an unchanged one is not made again, and every change is seen. */
    @Test
    void onlyAChangedRoomIsANewSnapshot() {
        var a = new Vec3(0, 70, 0);
        var b = new Vec3(1, 70, 0);
        var fish = List.of(body(1));
        java.util.function.Function<Vec3, Optional<String>> open = p -> Optional.of("minecraft:air");
        var first = SilverfishScan.snapshot(null, ice(a, b), open, true, List.of(), a);
        assertSame(first, SilverfishScan.snapshot(first, ice(b, a), open, true, List.of(), b));
        assertNotEquals(first, SilverfishScan.snapshot(first, ice(a), open, true, List.of(), a));
        assertNotEquals(first, SilverfishScan.snapshot(first, ice(a, b.add(1, 0, 0)), open, true, List.of(), a));
        assertNotEquals(first, SilverfishScan.snapshot(first, ice(a, b, b.add(1, 0, 0)), open, true, List.of(), a));
        assertNotEquals(first, SilverfishScan.snapshot(first, ice(a, b), open, false, List.of(), a));
        assertNotEquals(first, SilverfishScan.snapshot(first, ice(a, b),
                p -> Optional.of(p.equals(b) ? "minecraft:stone" : "minecraft:air"), true, List.of(), a));
        var under = SilverfishBoard.cellAt(fish.getFirst().position());
        var floor = ice(new Vec3(under.x(), Math.rint(fish.getFirst().box().min().y()) - 1, under.z()));
        var without = SilverfishScan.snapshot(null, floor, open, true, List.of(), a);
        var with = SilverfishScan.snapshot(without, floor, open, true, fish, a);
        assertNotEquals(without, with);
        assertSame(with, SilverfishScan.snapshot(with, floor, open, true, fish, a));
    }

    private static List<BlockSeen> ice(Vec3... positions) {
        return java.util.Arrays.stream(positions).map(p -> new BlockSeen("minecraft:ice", p, BlockSeen.Holder.PLACED,
                java.util.OptionalInt.empty())).toList();
    }
}
