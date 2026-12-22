package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class TargetsBoardTest {
    private final Vec3 feet = new Vec3(0, 0, 0), first = feet.add(10, 0, 0);
    private final TargetsBoard board = new TargetsBoard();

    private void start() {
        board.observe(feet, feet, List.of(new NameTag(1, "Inactive", first)), 0);
        assertTrue(board.light(first, 0));
    }

    @Test
    void discoversPlaneAndRejectsNoise() {
        assertFalse(board.light(first, 0));
        board.observe(feet, feet, List.of(), 0);
        assertFalse(board.light(feet.add(25, 0, 0), 0));
        start();
        assertEquals(first, board.target());
        assertTrue(board.blue(first, 10));
        assertFalse(board.blue(first, 10));
        assertEquals(1, board.hits());
        assertTrue(board.light(first.add(0, 1, 1), 20));
        assertFalse(board.light(first.add(1, 0, 0), 30));
        assertFalse(board.light(first.add(0, 0, 7), 30));
        assertEquals(2, board.stray());
        assertEquals(first.add(0, 1, 1), board.target());
    }

    @Test
    void graceAndTimeout() {
        start();
        board.observe(feet, null, List.of(), 100);
        assertFalse(board.visible(100));
        assertTrue(board.blue(first, 400));
        board.observe(feet, feet, List.of(), 600);
        assertFalse(board.expired(1800));
        assertEquals(1, board.hits());
        board.light(first, 1900);
        board.observe(feet, null, List.of(), 2000);
        assertTrue(board.expired(3200));
        assertFalse(board.blue(first, 3200));
    }

    @Test
    void ownChatFinishesOnce() {
        start();
        board.chat(true, 1000);
        assertEquals(new DeviceBoard.Completion("chat", true, 1), board.takeCompletion());
        board.chat(true, 1200);
        assertNull(board.takeCompletion());
        assertTrue(board.visible(3999));
        assertFalse(board.visible(4000));
        assertFalse(board.light(first.add(1, 0, 0), 4001));
    }

    @Test
    void nearbyTagWithOrWithoutTeammateChat() {
        for (boolean teammate : List.of(false, true)) {
            var b = new TargetsBoard();
            b.observe(feet, feet, List.of(), 0);
            b.light(first, 0);
            if (teammate) b.chat(false, 50);
            b.observe(feet, feet, List.of(new NameTag(1, "Active", first.add(20, 0, 0))), 500);
            assertFalse(b.finished());
            b.observe(feet, feet, List.of(new NameTag(1, "Active", first)), 1000);
            assertEquals(new DeviceBoard.Completion("tag", false, 1), b.takeCompletion());
        }
    }

    @Test
    void pollingCountsTransitionsIncludingRepeats() {
        board.observe(feet, feet, List.of(), 0);
        board.poll(Set.of(first), 0);
        board.poll(Set.of(first), 50);
        board.poll(Set.of(), 100);
        board.poll(Set.of(first), 150);
        board.poll(Set.of(), 200);
        assertEquals(2, board.hits());
        assertEquals(Set.of(first), board.marks());
    }
}
