package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.features.everyday.GriffinJudge.Stage;
import io.github.maltenn.skyblockultimate.features.everyday.GriffinJudge.Verdict;
import org.junit.jupiter.api.Test;

class WarnGateTest {
    private final WarnGate gate = new WarnGate();

    private boolean alert(Verdict verdict, long now) {
        return gate.alert(verdict, Stage.DIGGING, false, 3, 60, now);
    }

    @Test
    void waitsForAutopetAndCancelsOnSuccess() {
        assertFalse(alert(Verdict.WRONG_PET, 0));
        gate.graceFrom(2000);
        assertFalse(alert(Verdict.WRONG_PET, 3000));
        assertFalse(alert(Verdict.OK, 4000));
        assertFalse(alert(Verdict.OK, 7000));
        assertFalse(alert(Verdict.UNKNOWN_PET, 8000));
        assertFalse(alert(Verdict.UNKNOWN_PET, 90000));
    }

    @Test
    void cooldownAndReset() {
        assertFalse(alert(Verdict.WRONG_PET, 0));
        assertTrue(alert(Verdict.WRONG_PET, 3000));
        assertFalse(alert(Verdict.WRONG_PET, 62999));
        assertTrue(alert(Verdict.WRONG_PET, 63000));
        assertFalse(alert(Verdict.NO_PET, 64000));
        assertTrue(alert(Verdict.NO_PET, 67000));
        gate.reset();
        assertFalse(alert(Verdict.NO_PET, 68000));
        assertTrue(alert(Verdict.NO_PET, 71000));
    }

    @Test
    void readyIsOptInAndHoldingDoesNotDuplicate() {
        assertFalse(gate.alert(Verdict.LOW_RARITY, Stage.READY, false, 0, 60, 0));
        assertTrue(gate.alert(Verdict.LOW_RARITY, Stage.READY, true, 0, 60, 1));
        assertFalse(alert(Verdict.LOW_RARITY, 5000));
    }
}
