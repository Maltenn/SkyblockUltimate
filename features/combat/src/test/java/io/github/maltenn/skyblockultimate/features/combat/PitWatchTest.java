package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;

class PitWatchTest {
    private final Instant now = Instant.EPOCH;
    private final PitWatch watch = new PitWatch("50, 33,33,0,-1,100,2.5,bad", "test");
    private final Vec3 center = new Vec3(.5, .5, .5);

    @Test
    void crossingAndRearm() {
        watch.onHealth(100, 100, 2, now);
        assertTrue(watch.onHealth(1, 100, 2, now).isEmpty());
        watch.onHealth(100, 100, 3, now);
        assertEquals(List.of(50, 33), watch.onHealth(1, 100, 3, now));
        watch.onHealth(38, 100, 3, now);
        assertTrue(watch.onHealth(33, 100, 3, now).isEmpty());
        watch.onHealth(39, 100, 3, now);
        assertEquals(List.of(33), watch.onHealth(33, 100, 3, now));
        assertTrue(watch.onHealth(10, 200, 3, now).isEmpty());
        assertFalse(watch.state(now).active());
        watch.onHealth(140, 200, 3, now);
        watch.onHealth(-1, 0, 3, now);
        assertTrue(watch.onHealth(20, 200, 3, now.plusSeconds(6)).isEmpty());
    }

    @Test
    void timing() {
        watch.onHealth(45, 100, 4, now);
        watch.onHealth(30, 100, 4, now);
        assertEquals(1.5, watch.state(now).seconds());
        assertFalse(watch.state(now.plusMillis(1499)).burning());
        assertTrue(watch.state(now.plusMillis(1500)).burning());
        assertTrue(watch.state(now.plusMillis(7499)).active());
        assertFalse(watch.state(now.plusMillis(7500)).active());
    }

    private BlockSeen block(BlockSeen.Holder holder, int x) {
        return new BlockSeen("test", new Vec3(x, 0, 0), holder,
                holder == BlockSeen.Holder.PLACED ? OptionalInt.empty() : OptionalInt.of(1));
    }

    @Test
    void placedAndNearbyOnly() {
        var player = Optional.of(center);
        assertFalse(watch.onBlocks(List.of(block(BlockSeen.Holder.WORN, 0), block(BlockSeen.Holder.CARRIED, 0),
                block(BlockSeen.Holder.PLACED, 9)), player, now));
        var placed = List.of(block(BlockSeen.Holder.PLACED, 0));
        assertFalse(new PitWatch("33", "").onBlocks(placed, player, now));
        assertTrue(watch.onBlocks(placed, player, now));
        assertFalse(watch.onBlocks(placed, Optional.of(center.add(1, 1.5, 0)), now));
        assertTrue(watch.state(now).inPit());
        watch.onBlocks(placed, Optional.of(center.add(1, 0, .1)), now);
        assertFalse(watch.state(now).inPit());
        watch.onBlocks(placed, Optional.of(center.add(0, 1.51, 0)), now);
        assertFalse(watch.state(now).inPit());
    }
}
