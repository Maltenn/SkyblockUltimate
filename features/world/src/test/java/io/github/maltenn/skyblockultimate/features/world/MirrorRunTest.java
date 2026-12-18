package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.world.Vec3;

class MirrorRunTest {
    private final MirrorRun run = new MirrorRun();

    private void walk(int count) {
        run.start(MirrorRoom.LAVA_MAZE, new MirrorPoint(0, 64, 0), 0);
        for (int i = 0; i < count; i++) run.landing(new MirrorPoint(i, 64, 0));
    }

    @Test void resetAndLimit() {
        walk(250);
        assertEquals(200, run.size());
        run.fall(1000);
        run.landing(new MirrorPoint(0, 64, 0));
        assertEquals(1, run.size());
        assertEquals(1, run.falls());
        assertEquals(1, run.seconds());
    }

    @Test void cleanExit() {
        walk(5);
        var far = new Vec3(14, 90, .5);
        assertFalse(run.clean(6000, far));
        run.landing(new MirrorPoint(5, 64, 0));
        assertFalse(run.clean(4999, far));
        assertFalse(run.clean(5000, new Vec3(13.5, 90, .5)));
        assertTrue(run.clean(5000, far));
    }
}
