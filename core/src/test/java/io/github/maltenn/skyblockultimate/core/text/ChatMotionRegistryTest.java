package io.github.maltenn.skyblockultimate.core.text;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import org.junit.jupiter.api.Test;

class ChatMotionRegistryTest {
    private long now;
    private final ClientThread thread = new ClientThread();
    private final ChatMotionRegistry motion = new ChatMotionRegistry(thread, () -> now * 1_000_000);

    ChatMotionRegistryTest() {
        thread.bindToCurrentThread();
        motion.apply(true, true, 120);
    }

    @Test
    void carriesTheRemainingFractionAndCapsAtTwo() {
        motion.arrive(1, 1);
        assertEquals(1f, motion.lines());
        now = 60;
        assertEquals(0.125f, motion.lines());
        motion.arrive(2, 1);
        assertEquals(1.125f, motion.lines());
        motion.arrive(2, 1);
        assertEquals(2f, motion.lines());
        now = 180;
        assertEquals(0f, motion.lines());
    }

    @Test
    void fourthRowSuppressesTheWholeTickIncludingWraps() {
        motion.arrive(1, 3);
        motion.arrive(1, 1);
        motion.arrive(1, 1);
        assertEquals(0f, motion.lines());
        motion.arrive(2, 1);
        assertEquals(1f, motion.lines());
        now = 86400000;
        motion.arrive(3, 1);
        assertEquals(1f, motion.lines());
    }

    @Test
    void separateStartsAndDurationBounds() {
        var handle = motion.apply(true, true, 10);
        motion.arrive(1, 1);
        now = 30;
        motion.open();
        now = 60;
        assertEquals(0f, motion.lines());
        assertEquals(0.125f, motion.input());
        handle.set(true, true, 400);
        motion.open();
        now += 125;
        assertEquals(0.125f, motion.input());
        handle.close();
        assertEquals(0f, motion.input());
    }
}
