package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

class SimonSequenceTest {
    private final SimonSequence seq = new SimonSequence();
    private final Vec3 a = new Vec3(0,0,0), b = a.add(1,0,0), c = a.add(2,0,0);

    private void show(Vec3... cells) {
        for (var cell : cells) seq.lit(cell, 0);
        seq.buttonsBack(1);
    }

    @Test
    void everyStageAndOwnPresses() {
        var all = List.of(b, a, c, a);
        for (int n = 1; n <= SimonSequence.STAGES; n++) {
            var stage = all.subList(0, n);
            seq.buttonsGone(0);
            show(stage.toArray(Vec3[]::new));
            assertEquals(stage, seq.sequence());
            assertFalse(seq.uncertain());
            for (var cell : stage) {
                assertEquals(Optional.of(cell), seq.next(0));
                seq.pressed(cell, 2);
            }
            assertEquals(n, seq.progress());
        }
        assertEquals(SimonSequence.State.DONE, seq.state());
        seq.started(3);
        assertEquals(0, seq.stage());
        assertEquals(0, seq.progress());
    }

    @Test
    void strayCallsWrongPressAndRecovery() {
        seq.buttonsBack(0);
        seq.pressed(a, 0);
        assertEquals(SimonSequence.State.IDLE, seq.state());
        seq.lit(a, 0);
        seq.buttonsGone(0);
        seq.pressed(b, 0);
        seq.lit(b, 0);
        seq.buttonsBack(1);
        seq.pressed(a, 2);
        seq.pressed(a, 3);
        assertTrue(seq.offSequence());
        assertEquals(1, seq.progress());
        seq.lit(b, 4);
        assertEquals(SimonSequence.State.SHOWING, seq.state());
        seq.lit(c, 5);
        seq.buttonsBack(6);
        assertTrue(seq.repaired());
        assertFalse(seq.offSequence());
        assertEquals(List.of(a,b,c), seq.sequence());
    }

    @Test
    void conflictAndTimeout() {
        show(a,b);
        show(c,b);
        assertTrue(seq.uncertain());
        assertEquals(List.of(c,b), seq.sequence());
        show(a,b,c,a);
        seq.tick(20_000);
        assertEquals(SimonSequence.State.INPUT, seq.state());
        seq.tick(20_001);
        assertEquals(SimonSequence.State.DONE, seq.state());
    }
}
