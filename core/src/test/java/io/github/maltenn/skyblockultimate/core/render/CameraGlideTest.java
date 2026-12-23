package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import org.junit.jupiter.api.Test;

class CameraGlideTest {
    private long now;
    private final CameraGlide glide = new CameraGlide(() -> now);

    @Test
    void frozenClockEaseAndContinuousRetarget() {
        glide.jump(new Vec3(8, 4, -4), 80);
        assertEquals(new Vec3(-8, -4, 4), glide.offset());
        now = 40_000_000;
        assertEquals(new Vec3(-2, -1, 1), glide.offset());
        var before = glide.offset();
        glide.jump(new Vec3(-3, 2, 7), 80);
        assertEquals(before, glide.offset().add(-3, 2, 7));
        now += 80_000_000;
        assertSame(CameraGlide.ZERO, glide.offset());
        assertFalse(glide.active());
    }

    @Test
    void gapsAndCancellationLeaveNoOffset() {
        glide.jump(new Vec3(4, 0, 0), 200);
        now = Long.MAX_VALUE;
        assertSame(CameraGlide.ZERO, glide.offset());
        glide.jump(new Vec3(4, 0, 0), 80);
        glide.cancel();
        assertSame(CameraGlide.ZERO, glide.offset());
    }

    @Test
    void onlyPlausibleForwardJumpsWithinBothLimits() {
        var look = new Vec3(0, 0, 1);
        assertTrue(CameraGlide.matches(new Vec3(0.5, 1, 8), look, 8));
        assertTrue(CameraGlide.matches(new Vec3(0, 0, 65), look, 65));
        assertFalse(CameraGlide.matches(new Vec3(0, 0, 65.01), look, 65));
        assertFalse(CameraGlide.matches(new Vec3(0, 0, 12), look, 8));
        assertFalse(CameraGlide.matches(new Vec3(0, 0, -4), look, 8));
        assertFalse(CameraGlide.matches(new Vec3(4, 0, 1), look, 8));
        assertFalse(CameraGlide.matches(new Vec3(0, 0, 0.2), look, 8));
        assertFalse(CameraGlide.matches(new Vec3(0, 0, 1), look, 0));
    }

    @Test
    void newestOnlyClampsAndRestores() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new CameraGlideRegistry(thread);
        registry.listen((use, range) -> now = range);
        var first = registry.request(1);
        assertEquals(40, registry.duration());
        var last = registry.request(500);
        assertEquals(200, registry.duration());
        first.used(null, 8);
        assertEquals(0, now);
        last.used(null, 100);
        assertEquals(65, now);
        first.set(75);
        assertEquals(75, registry.duration());
        first.close();
        first.set(60);
        assertEquals(200, registry.duration());
        last.close();
        assertEquals(0, registry.duration());
    }
}
