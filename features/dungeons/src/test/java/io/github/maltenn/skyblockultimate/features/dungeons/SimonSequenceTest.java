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
    void randomRunsWithStrayStepsAlwaysLeadToTheEnd() {
        var random = new Random(5);
        for (int run = 0; run < 500; run++) {
            seq.reset(0);
            // The device picks each new step freely, so buttons repeat.
            var all = new ArrayList<Vec3>();
            for (int n = 1; n <= SimonSequence.LAST; n++) {
                all.add(new Vec3(random.nextInt(4), random.nextInt(4), 0));
                seq.buttonsGone(0);
                show(all.toArray(Vec3[]::new));
                assertEquals(all, seq.sequence());
                assertFalse(seq.uncertain());
                assertFalse(seq.repaired());
                for (var cell : all) {
                    assertEquals(Optional.of(cell), seq.next(0));
                    var other = new Vec3(9, 9, 9);
                    if (random.nextInt(4) == 0) {
                        seq.pressed(other, 2);
                        assertTrue(seq.offSequence());
                    }
                    seq.pressed(cell, 2);
                    assertFalse(seq.offSequence());
                }
            }
            assertEquals(SimonSequence.State.DONE, seq.state());
        }
        seq.started(3);
        assertEquals(0, seq.stage());
        assertEquals(0, seq.progress());
    }

    @Test
    void aFifthStageIsStillFollowed() {
        show(a, b, c, a);
        for (var cell : List.of(a, b, c, a)) seq.pressed(cell, 2);
        assertEquals(SimonSequence.State.DONE, seq.state());
        // Buttons that come back alone are no showing.
        seq.buttonsGone(3);
        seq.buttonsBack(4);
        assertEquals(SimonSequence.State.DONE, seq.state());
        show(a, b, c, a, b);
        assertEquals(List.of(a, b, c, a, b), seq.sequence());
        assertFalse(seq.uncertain());
        for (var cell : List.of(a, b, c, a, b)) seq.pressed(cell, 5);
        assertEquals(SimonSequence.State.DONE, seq.state());
    }

    @Test
    void severalQuickStartsAskForTheLastTwo() {
        seq.started(0);
        seq.lit(a, 100);
        seq.started(200);
        seq.lit(b, 300);
        seq.started(400);
        seq.lit(c, 500);
        seq.buttonsBack(900);
        assertEquals(List.of(b, c), seq.sequence());
        assertFalse(seq.uncertain());
        show(b, c, a);
        assertEquals(List.of(b, c, a), seq.sequence());
        // One start and three flashes: somebody else pressed too, and we did not see how often.
        seq.started(5000);
        assertEquals(0, seq.stage());
        show(a, b, c);
        assertEquals(List.of(a, b, c), seq.sequence());
        seq.started(9000);
        seq.started(9100);
        show(a, b);
        assertTrue(seq.uncertain());
    }

    @Test
    void aLoneFlashIsANewStart() {
        show(a, b, c);
        show(b);
        assertEquals(List.of(b), seq.sequence());
        assertFalse(seq.repaired());
        show(b, a);
        assertEquals(List.of(b, a), seq.sequence());
        assertFalse(seq.uncertain());
    }

    @Test
    void quietDeviceIsStoppedOrDone() {
        show(a, b);
        seq.buttonsGone(1000);
        seq.tick(3999);
        assertFalse(seq.stopped());
        seq.tick(4000);
        assertTrue(seq.stopped());
        show(c);
        assertFalse(seq.stopped());
        assertEquals(List.of(c), seq.sequence());
        show(a, b, c, a);
        seq.buttonsGone(5000);
        seq.tick(8000);
        assertTrue(seq.stopped());
        seq.deviceDone(8100);
        seq.tick(8200);
        assertEquals(SimonSequence.State.DONE, seq.state());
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
