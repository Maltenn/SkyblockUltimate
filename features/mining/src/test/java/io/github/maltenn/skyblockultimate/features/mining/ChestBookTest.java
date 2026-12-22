package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.ChestBook.State.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class ChestBookTest {
    private static final Vec3 HERE = new Vec3(50, 60, 70);
    private final ChestBook book = new ChestBook();

    private BlockSeen block(int offset) {
        return new BlockSeen("minecraft:chest", HERE.add(offset, 0, 0), BlockSeen.Holder.PLACED, OptionalInt.empty());
    }

    private void discover(long now) {
        book.broke(HERE, now);
        book.found(now);
        book.scan(List.of(block(0)), HERE, now);
    }

    @Test
    void snapshotFollowsDiscoveryLostReadsAndWorldReset() {
        discover(0);
        var original = book.locked();
        book.unavailable();
        assertTrue(book.nearest(HERE).isEmpty());
        assertTrue(original.getFirst().block().isPresent());
        book.clear();
        assertTrue(book.soonest(100).isEmpty());
        discover(200);
        assertEquals(200, book.nearest(HERE).orElseThrow().foundAt());
        book.opened(HERE, 300);
        assertTrue(book.locked().isEmpty());
    }

    @Test
    void prefersExactThenNewestAndRequiresDiscovery() {
        book.broke(HERE, 0);
        book.broke(HERE.add(4, 0, 0), 10);
        var blocks = List.of(block(1), block(3), block(0));
        book.scan(blocks, HERE, 10);
        assertTrue(book.locked().isEmpty());
        book.found(20);
        book.found(30);
        book.scan(blocks, HERE, 40);
        assertEquals(2, book.locked().size());
        assertEquals(HERE, book.locked().getFirst().block().orElseThrow());
        assertEquals(block(3).position(), book.locked().getLast().block().orElseThrow());
        assertTrue(book.locked().stream().noneMatch(ChestBook.Chest::guessed));
        book.clear();
        assertTrue(book.locked().isEmpty());
    }

    @Test
    void ambiguousOrStaleBreak() {
        book.broke(HERE, 0);
        book.found(11000);
        book.scan(List.of(block(0), block(1)), HERE, 14000);
        var c = book.soonest(14000).orElseThrow();
        assertTrue(c.block().isEmpty());
        assertEquals(57, ChestBook.left(c, 14000, 60));
        book.found(15000);
        book.scan(List.of(block(2)), HERE, 15001);
        assertTrue(book.nearest(HERE).orElseThrow().guessed());
    }

    @Test
    void vanishedBeatsNearestAndEarlyLossIsAnOpening() {
        discover(0);
        book.found(500);
        book.scan(List.of(block(0), block(4)), HERE, 600);
        book.scan(List.of(block(0)), HERE, 8000);
        var opened = book.opened(HERE, 9500).orElseThrow();
        assertEquals(OPENED, opened.state());
        assertEquals(block(4).position(), opened.block().orElseThrow());
        book.scan(List.of(), HERE, 10000);
        book.scan(List.of(), HERE, 13001);
        assertTrue(book.locked().isEmpty());
        assertEquals(OPENED, book.drain().getLast().chest().state());
        assertEquals("", book.samples());
    }

    @Test
    void observedTimeExcludesChatGraceAndSurvivesRestore() {
        long now = 0;
        for (long age : List.of(30L, 42L, 38L)) {
            assertEquals(60, book.lifetime(60));
            discover(now);
            now += age * 1000;
            book.scan(List.of(), HERE, now);
            book.tick(now + 3001, 60);
            assertEquals(EXPIRED, book.drain().getLast().chest().state());
            now += 15000;
        }
        assertEquals("30,42,38", book.samples());
        assertEquals(38, book.lifetime(60));
        var restored = new ChestBook();
        restored.restore(book.samples());
        assertEquals(book.samples(), restored.samples());
        assertEquals(38, restored.lifetime(60));
    }

    @Test
    void lostCanReturnButNeverTrainsOnTimeout() {
        discover(0);
        book.scan(List.of(), HERE.add(15, 0, 0), 5000);
        var lost = book.locked().getFirst();
        assertEquals(LOST, lost.state());
        assertEquals(55, ChestBook.left(lost, 5000, 60));
        book.scan(List.of(block(0)), HERE, 10000);
        assertEquals(LOCKED, book.locked().getFirst().state());
        book.scan(List.of(), HERE.add(15, 0, 0), 12000);
        book.tick(61000, 60);
        assertEquals(0, ChestBook.left(lost, 61000, 60));
        assertEquals(EXPIRED, book.drain().getLast().chest().state());
        assertEquals("", book.samples());
    }
}
