package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.BlazeDirection.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.BlazeDirection.Direction.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class BlazeDirectionTest {
    @Test
    void evidence() {
        assertEquals("none", decide("auto", UNKNOWN, UNKNOWN, UNKNOWN, UNKNOWN).evidence());
        assertEquals("height", decide("auto", UNKNOWN, UNKNOWN, UNKNOWN, LOWEST_FIRST).evidence());
        assertEquals("chest", decide("auto", UNKNOWN, UNKNOWN, LOWEST_FIRST, UNKNOWN).evidence());
        assertEquals("kill", decide("auto", UNKNOWN, LOWEST_FIRST, UNKNOWN, UNKNOWN).evidence());
        assertEquals("setting", decide("highest_first", UNKNOWN, UNKNOWN, UNKNOWN, UNKNOWN).evidence());
        var conflict = decide("auto", UNKNOWN, UNKNOWN, LOWEST_FIRST, HIGHEST_FIRST);
        assertEquals("chest_conflict", conflict.evidence());
        assertEquals(LOWEST_FIRST, conflict.direction());
        assertEquals(HIGHEST_FIRST, decide("auto", UNKNOWN, HIGHEST_FIRST, LOWEST_FIRST, LOWEST_FIRST).direction());
        assertEquals(LOWEST_FIRST, decide("lowest_first", UNKNOWN, HIGHEST_FIRST, HIGHEST_FIRST, HIGHEST_FIRST).direction());
    }

    @Test
    void relativeGeometry() {
        for (int base : List.of(0, 100)) {
            var column = IntStream.rangeClosed(1, 9).mapToObj(i -> new BlazeRoster.Entry(i, i,
                    new Vec3(0, base + i, 0), Optional.empty(), true)).toList();
            assertEquals(UNKNOWN, height(column, base + 2));
            assertEquals(LOWEST_FIRST, height(column, base));
            assertEquals(HIGHEST_FIRST, height(column, base + 10));
            assertEquals(UNKNOWN, chest(column, List.of(block(base + 5))));
            assertEquals(LOWEST_FIRST, chest(column, List.of(block(base))));
            assertEquals(HIGHEST_FIRST, chest(column, List.of(block(base + 10))));
        }
    }

    private BlockSeen block(int y) {
        return new BlockSeen("minecraft:chest", new Vec3(0, y, 0), BlockSeen.Holder.PLACED, OptionalInt.empty());
    }
}
