package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import java.util.OptionalDouble;

class BloodPhaseTest {
    private final BloodPhase phase = new BloodPhase();

    @Test
    void script() {
        phase.open(0);
        phase.greeting(1000);
        phase.greeting(2000);
        phase.open(3000);
        phase.summon(4000);
        assertTrue(phase.move(5000, OptionalDouble.of(60)));
        assertFalse(phase.move(6000, OptionalDouble.empty()));
        assertEquals(3, phase.delay());
        assertEquals(1, phase.lag());
        assertEquals(BloodPhase.State.SPAWNING, phase.state());
        phase.spawned(7000);
        phase.summon(8000);
        phase.done(9000);
        phase.failed(10000);
        assertEquals(1, phase.summons());
        assertEquals(6000, phase.spawnMillis());
        assertEquals(8000, phase.elapsed(12000));
        assertEquals(BloodPhase.State.DONE, phase.state());
    }

    @Test
    void failed() {
        phase.spawned(0);
        phase.summon(0);
        phase.done(0);
        assertFalse(phase.move(0, OptionalDouble.empty()));
        phase.open(100);
        phase.greeting(5200);
        phase.failed(5300);
        phase.open(6000);
        assertEquals(5200, phase.start());
        assertEquals(BloodPhase.State.FAILED, phase.state());
    }
}
