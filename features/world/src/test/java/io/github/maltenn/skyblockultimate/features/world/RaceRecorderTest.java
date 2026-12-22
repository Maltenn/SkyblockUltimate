package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class RaceRecorderTest {
    @Test
    void spacingDuplicatesAndCap() {
        var recorder = new RaceRecorder();
        recorder.sample(new Vec3(0, 70, 0), 0, 6);
        recorder.sample(new Vec3(0, 70, 0), 1, 6);
        recorder.sample(new Vec3(5, 70, 0), 2, 6);
        assertEquals(1, recorder.points().size());
        for (int i = 1; i <= 210; i++) recorder.sample(new Vec3(i * 6, 70, 0), i, 6);
        assertEquals(200, recorder.points().size());
    }

    @Test
    void nearbyStableLandingRefinesBreadcrumb() {
        var recorder = new RaceRecorder();
        recorder.sample(new Vec3(0, 70, 0), 0, 6);
        recorder.sample(new Vec3(7, 72, 0), 1, 6);
        for (int i = 2; i <= 4; i++) recorder.sample(new Vec3(9, 70, 0), i, 6);
        assertEquals(2, recorder.points().size());
        assertEquals(new MirrorPoint(9, 69, 0), recorder.points().getLast().block());
    }
}
