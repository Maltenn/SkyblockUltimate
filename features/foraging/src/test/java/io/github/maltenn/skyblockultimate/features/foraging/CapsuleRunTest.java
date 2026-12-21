package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.CapsuleRun.Outcome.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class CapsuleRunTest {
    private final CapsuleRun run = new CapsuleRun();

    @Test void orderedPerKind() {
        run.start("A", 0, Optional.empty());
        run.start("B", 10, Optional.empty());
        run.start("A", 20, Optional.empty());
        assertEquals(30, run.close("A", ESCAPED, 30).orElseThrow().millis());
        assertEquals(20, run.close("A", ESCAPED, 40).orElseThrow().millis());
        run.start("A", 50, Optional.empty());
        assertEquals(3, run.close("A", CAUGHT, 60).orElseThrow().number());
        run.start("A", 70, Optional.empty());
        assertEquals(1, run.open.getLast().number());
        assertEquals("B", run.open.getFirst().critter());
        assertTrue(run.close("C", CAUGHT, 80).isEmpty());
    }

    @Test void losses() {
        for (int i = 0; i < 8; i++) assertTrue(run.start("A" + i, i, Optional.empty()).isEmpty());
        var dropped = run.start("B", 8, Optional.empty()).orElseThrow();
        assertEquals("A0", dropped.critter());
        assertEquals(LOST, dropped.outcome());
        assertEquals(8, run.open.size());
        assertTrue(run.expire(100, 100).isEmpty());
        assertEquals(LOST, run.expire(101, 100).orElseThrow().outcome());
    }
}
