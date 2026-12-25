package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MarkFadesTest {
    private static final int COLOR = 0xFF8866FF;
    private final MarkFades fades = new MarkFades();
    private WorldShapeRegistry registry;
    private double time = 1000;

    @BeforeEach
    void setUp() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        registry = new WorldShapeRegistry(thread);
        frame(0);
    }

    private static Shape line(double x) {
        return new Shape.Line(new Vec3(x, 0, 0), new Vec3(x, 1, 0), COLOR, false);
    }

    private List<WorldShapeRegistry.Tagged> frame(double ms) {
        time += ms;
        return fades.of(registry.tagged(), time, false);
    }

    private static int alpha(List<WorldShapeRegistry.Tagged> groups, int index) {
        return ((Shape.Line) groups.get(index).shapes().getFirst()).argb() >>> 24;
    }

    @Test
    void marksFadeInThenRestWithoutCopies() {
        registry.add(List.of(line(0)));
        int last = alpha(frame(16), 0);
        assertEquals(0, last);
        for (int i = 0; i < 9; i++) {
            int now = alpha(frame(16), 0);
            assertTrue(now > last);
            last = now;
        }
        frame(20);
        assertSame(registry.tagged(), frame(16), "at rest nothing is copied");
    }

    @Test
    void marksFadeOutAndAreGone() {
        var handle = registry.add(List.of(line(0)));
        settle();
        handle.close();
        assertEquals(255, alpha(frame(16), 0));
        int half = alpha(frame(60), 0);
        assertTrue(half > 90 && half < 160, "half way: " + half);
        assertEquals(0, frame(70).size());
        assertSame(registry.tagged(), frame(16));
    }

    @Test
    void movingMarksAndNewHandlesForTheSameThingNeverFlicker() {
        var handle = registry.add(List.of(line(0)));
        settle();
        for (int i = 1; i < 5; i++) {
            handle.set(List.of(line(i)));
            assertEquals(255, alpha(frame(16), 0));
        }
        handle.close();
        registry.add(List.of(line(9)));
        var now = frame(16);
        assertEquals(1, now.size());
        assertEquals(255, alpha(now, 0));
    }

    @Test
    void aMarkThatComesBackGoesOnFromWhereItWas() {
        var handle = registry.add(List.of(line(0)));
        settle();
        handle.set(List.of());
        frame(16);
        int low = alpha(frame(60), 0);
        handle.set(List.of(line(0)));
        int back = alpha(frame(0), 0);
        assertEquals(low, back, 3);
        assertTrue(alpha(frame(30), 0) > back);
    }

    @Test
    void anotherWorldOrReducedMotionFadesNothing() {
        var handle = registry.add(List.of(line(0)));
        settle();
        handle.close();
        assertEquals(0, frame(5000).size());
        registry.add(List.of(line(1)));
        assertEquals(255, alpha(fades.of(registry.tagged(), time += 16, true), 0));
    }

    private void settle() {
        for (int i = 0; i < 20; i++) {
            frame(16);
        }
    }
}
