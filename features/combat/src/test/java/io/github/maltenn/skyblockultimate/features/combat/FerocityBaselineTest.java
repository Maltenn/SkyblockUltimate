package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class FerocityBaselineTest {
    @Test
    void requiresUninterruptedIdleTime() {
        var baseline = new FerocityBaseline(30);
        baseline.accept(60, false, 0);
        baseline.accept(60, true, 29999);
        baseline.accept(90, true, 80000);
        assertTrue(baseline.baseline().isEmpty());
        baseline.accept(90, false, 90000);
        baseline.accept(90, false, 119999);
        assertTrue(baseline.baseline().isEmpty());
        baseline.accept(90, false, 120000);
        assertEquals(90, baseline.baseline().orElseThrow());
        baseline.accept(120, true, 130000);
        baseline.accept(120, true, 170000);
        assertEquals(30, baseline.bonus());
        baseline.accept(80, false, 180000);
        assertEquals(0, baseline.bonus());
    }
}
