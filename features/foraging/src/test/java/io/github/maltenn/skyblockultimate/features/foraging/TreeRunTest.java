package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class TreeRunTest {
    private final Vec3 tree = new Vec3(0, 64, 0);

    private TreeScan.Seen seen(int percent) {
        return new TreeScan.Seen(1, "fig", percent, true, 1, tree);
    }

    @Test
    void rateNeedsSustainedReadingsAndExpiresOnPlateau() {
        var run = new TreeRun(seen(20), 0);
        assertTrue(run.estimate().isEmpty());
        run.read(seen(50), 6000);
        assertEquals(new TreeRun.Estimate(5, 10), run.estimate().orElseThrow());
        run.read(seen(50), 8000);
        assertTrue(run.estimate().isEmpty());
        run.read(seen(60), 18001);
        assertTrue(run.estimate().isEmpty());
        run.read(seen(61), 18100);
        assertTrue(run.estimate().isEmpty());
    }

    @Test
    void flatAndLost() {
        var run = new TreeRun(seen(60), 0);
        run.read(seen(60), 2000);
        assertTrue(run.estimate().isEmpty());
        assertFalse(run.gone(tree));
        assertFalse(run.active());
        assertFalse(run.chat(7001));
        assertFalse(new TreeRun(seen(94), 0).gone(tree.add(13, 0, 0)));
    }

    @Test
    void disappearanceAndChatAreExclusive() {
        var run = new TreeRun(seen(94), 0);
        assertTrue(run.gone(tree.add(12, 0, 0)));
        assertFalse(run.gone(tree));
        assertFalse(run.chat(500));
        var timber = new TreeRun(seen(30), 0);
        assertTrue(timber.chat(6000));
        assertFalse(timber.gone(tree));
        var late = new TreeRun(seen(30), 0);
        assertFalse(late.gone(tree));
        assertTrue(late.chat(5000));
    }
}
