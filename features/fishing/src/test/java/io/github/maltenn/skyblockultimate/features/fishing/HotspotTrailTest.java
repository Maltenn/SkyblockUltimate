package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class HotspotTrailTest {
    static final Vec3 ORIGIN = new Vec3(0, 65, 0);
    static final Vec3 TARGET = new Vec3(80, 65, 0);

    // Construct independently from the launch vector and sample only the first 12% of the curve.
    static Vec3 sample(Vec3 target, double yaw, double pitch, int index) {
        double t = index / 120.0, u = 1 - t;
        double a = 3 * t * u * u;
        double b = t * t * (1.5 * u + t);
        return ORIGIN.add(a * 4 * Math.cos(pitch) * Math.cos(yaw) + b * target.x(),
                a * (3 - 4 * Math.sin(pitch)) + b * (target.y() - ORIGIN.y()),
                a * 4 * Math.cos(pitch) * Math.sin(yaw) + b * target.z());
    }

    @Test
    void roundTripAndDoubleClick() {
        for (double yaw : List.of(0., 1.5, 3., -1.2)) {
            for (double pitch : List.of(0., Math.PI / 6, -Math.PI / 6)) {
                var target = ORIGIN.add(92 * Math.cos(yaw), -22 * Math.sin(pitch), 92 * Math.sin(yaw));
                var trail = new HotspotTrail();
                trail.start(ORIGIN, 0);
                for (int i = 0; i < 15; i++) {
                    Vec3 point = sample(target, yaw, pitch, i);
                    trail.flame(point, 1, i * 40L);
                    trail.flame(point.add(.001, 0, 0), 1, i * 40L + 1);
                }
                assertFalse(trail.start(ORIGIN, 760));
                assertFalse(trail.ready(959));
                assertTrue(trail.ready(960));
                assertTrue(target.distanceTo(trail.finish()) < 3);
                assertTrue(trail.start(ORIGIN, 961));
            }
        }
    }

    @Test
    void repeatedFlamesDoNotBendTheCurve() {
        var trail = new HotspotTrail();
        trail.start(ORIGIN, 0);
        for (int i = 0; i < 15; i++) {
            trail.flame(sample(TARGET, 0, 0, i), 1, i * 40L);
            if (i >= 2) trail.flame(sample(TARGET, 0, 0, i - 2), 1, i * 40L + 1);
        }
        assertTrue(TARGET.distanceTo(trail.finish()) < 3);
    }

    @Test
    void constraints() {
        var trail = new HotspotTrail();
        for (int n = 2; n <= 3; n++) {
            trail.start(ORIGIN, n * 2000L);
            for (int i = 0; i < n; i++) trail.flame(ORIGIN.add(i, 0, 0), 1, n * 2000L + i);
            assertNull(trail.finish());
        }
        trail.start(ORIGIN, 8000);
        for (int i = 0; i < 4; i++) {
            trail.flame(TARGET.add(i, 0, 0), 1, 8050);
            trail.flame(ORIGIN.add(i, 0, 0), 2, 8100);
            trail.flame(ORIGIN.add(i, 0, 0), 1, 9001);
        }
        assertNull(trail.finish());
        trail.start(ORIGIN, 10000);
        for (int i = 0; i < 6; i++) trail.flame(sample(TARGET, 0, 0, i), 1, 10000 + i);
        trail.flame(TARGET, 1, 10100);
        assertNull(trail.finish());
        trail.start(ORIGIN, 12000);
        for (int i = 0; i < 15; i++) trail.flame(sample(new Vec3(450, 65, 0), 0, 0, i), 1, 12000 + i);
        assertNull(trail.finish());
        assertFalse(trail.watching(13500));
    }

    @Test
    void liveBeforeLearnedBeforeRaw() {
        var learned = new HotspotSpots();
        assertEquals("guess", HotspotTrail.snap(TARGET, List.of(), learned).source());
        learned.learn(TARGET.add(1, 0, 0));
        assertEquals("seen", HotspotTrail.snap(TARGET, List.of(), learned).source());
        var live = new HotspotRead.Spot(new io.github.maltenn.skyblockultimate.api.world.NameTag(
                1, "HOTSPOT", TARGET.add(15, 0, 0)), false);
        var guess = HotspotTrail.snap(TARGET, List.of(live), learned);
        assertEquals("live", guess.source());
        assertEquals(live.position, guess.position());
    }
}
