package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Optional;

class LandingDetectorTest {
    private final LandingDetector detector = new LandingDetector();
    private long now;

    private Optional<MirrorPoint> read(double x, double y) {
        return detector.sample(new Vec3(x, y, -.1), now += 100);
    }

    @Test void arcAndSlab() {
        for (double y : new double[]{51, 51.7, 52.2, 52.6, 52.6, 52.5, 52.5}) assertTrue(read(1, y).isEmpty());
        assertEquals(new MirrorPoint(1, 52, -1), read(1, 52.5).orElseThrow());
        for (int i = 0; i < 20; i++) assertTrue(read(1, 52.5).isEmpty());
    }

    @Test void floor() {
        assertTrue(read(.8, 53).isEmpty());
        assertTrue(read(.8, 53).isEmpty());
        assertEquals(new MirrorPoint(0, 52, -1), read(.8, 53).orElseThrow());
        assertTrue(read(.8, 53).isEmpty());
        assertTrue(read(1.1, 53).isEmpty());
        assertEquals(1, read(1.7, 53).orElseThrow().x());
        detector.reset();
        assertTrue(read(1.7, 53).isEmpty());
    }
}
