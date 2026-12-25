package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class FirstArrivalTest {
    private final FirstArrival first = new FirstArrival();
    private final Object listener = new Object();
    private final Object level = new Object();

    @Test
    void skipsRelativePacketsAndKeepsFirstAbsoluteEvenBeforeChunks() {
        first.observe(listener, level, false, 1, 2, 3, 0, 0);
        assertTrue(first.read(listener, level).isEmpty());
        first.observe(listener, level, true, 4, 5, 6, 270, 10);
        var arrival = first.read(listener, level).orElseThrow();
        assertEquals(new Vec3(4, 5, 6), arrival.feet());
        assertEquals(new Look(-90, 10), arrival.look());
        first.observe(listener, level, true, 8, 9, 10, 0, 0);
        assertSame(arrival, first.read(listener, level).orElseThrow());
    }

    @Test
    void levelAndConnectionUseIdentityEvenAtTheSameSpawn() {
        var world = new String("world");
        var next = new String("world");
        first.observe(listener, world, true, 1, 2, 3, 0, 0);
        var old = first.read(listener, world).orElseThrow();
        assertTrue(first.read(listener, next).isEmpty());
        first.observe(listener, next, false, 1, 2, 3, 0, 0);
        assertTrue(first.read(listener, next).isEmpty());
        first.observe(listener, next, true, 1, 2, 3, 0, 0);
        assertNotSame(old, first.read(listener, next).orElseThrow());
        var reconnect = new Object();
        assertTrue(first.read(reconnect, next).isEmpty());
        first.observe(reconnect, next, true, 7, 2, 3, 0, 0);
        assertEquals(7, first.read(reconnect, next).orElseThrow().feet().x());
        assertTrue(first.read(null, null).isEmpty());
    }
}
