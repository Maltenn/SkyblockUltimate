package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Instant;

class SplashStackTest {
    private final SplashStack stack = new SplashStack();
    private final Instant start = Instant.EPOCH;

    private void hit(int id, double x, double y, int millis) {
        Instant now = start.plusMillis(millis);
        stack.begin(now);
        stack.offer(new NameTag(id, "1000", new Vec3(x, y, 0)), 1000, now);
    }

    @Test
    void groupsFromFirstPositionAndTime() {
        hit(1, 0, 0, 0);
        hit(2, .8, 1, 0);
        hit(3, .5, 0, 0);
        assertTrue(stack.decision(1, "1000").hidden());
        assertTrue(stack.decision(2, "1000").hidden());
        assertEquals(new SplashStack.Decision(false, 3000, 3), stack.decision(3, "1000"));
        hit(4, 1.2, 0, 0);
        hit(5, 0, 1.1, 0);
        assertNull(stack.decision(4, "1000"));
        assertNull(stack.decision(5, "1000"));
        hit(6, 0, 0, 999);
        assertEquals(4, stack.decision(6, "1000").count());
        hit(7, 0, 0, 1000);
        assertNull(stack.decision(7, "1000"));
        assertNull(stack.decision(6, "1000"));
        stack.begin(start.plusSeconds(3));
        assertEquals(0, stack.size());
    }

    @Test
    void bounded() {
        for (int id = 0; id < 300; id++) {
            hit(id, id, 0, 0);
        }
        assertEquals(256, stack.size());
    }
}
