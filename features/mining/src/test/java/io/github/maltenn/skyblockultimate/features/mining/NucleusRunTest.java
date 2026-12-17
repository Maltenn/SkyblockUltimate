package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.mining.NucleusRun.Status;
import java.util.Map;
import org.junit.jupiter.api.Test;

class NucleusRunTest {
    private final NucleusRun run = new NucleusRun();

    @Test
    void partialTabOverridesOnlyNamedCrystals() {
        run.found(Crystal.JADE);
        assertEquals(1, run.count(Status.FOUND));
        run.placed(Crystal.JADE);
        run.found(Crystal.JADE);
        assertEquals(1, run.count(Status.PLACED));
        assertEquals(0, run.count(Status.FOUND));
        run.found(Crystal.AMBER);
        run.fromTab(Map.of(Crystal.JADE, Status.MISSING));
        assertEquals(4, run.count(Status.MISSING));
        assertEquals(1, run.count(Status.FOUND));
        run.completed();
        assertEquals(5, run.count(Status.MISSING));
    }

    @Test
    void nearestMissingThenCentreUntilPlaced() {
        Vec3 p = new Vec3(400, 90, 400);
        var known = Map.of(Crystal.JADE, p.add(5, 0, 0), Crystal.TOPAZ, p);
        assertTrue(run.next(Map.of(), p).isEmpty());
        assertEquals(Crystal.TOPAZ.structure, run.next(known, p).orElseThrow().name());
        run.found(Crystal.TOPAZ);
        assertEquals(Crystal.JADE.structure, run.next(known, p).orElseThrow().name());
        run.placed(Crystal.JADE);
        assertTrue(run.next(known, p).isEmpty());
        for (Crystal c : Crystal.values()) run.found(c);
        assertEquals("Nucleus", run.next(known, p).orElseThrow().name());
        for (Crystal c : Crystal.values()) run.placed(c);
        assertTrue(run.next(known, p).isEmpty());
    }
}
