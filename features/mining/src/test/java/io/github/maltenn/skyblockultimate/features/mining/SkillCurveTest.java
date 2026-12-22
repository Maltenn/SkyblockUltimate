package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SkillCurveTest {
    @Test
    void cumulativeAndInverse() {
        assertEquals(55172425, SkillCurve.cumulative(50));
        assertEquals(74172425, SkillCurve.cumulative(54));
        assertEquals(111672425, SkillCurve.cumulative(60));
        assertEquals(55, SkillCurve.levelForNeeded(5500000, 50000));
        assertEquals(33, SkillCurve.levelForNeeded(1500000, 50000));
        assertEquals(1, SkillCurve.levelForNeeded(50, 0));
        assertEquals(-1, SkillCurve.levelForNeeded(0, 50000));
        assertEquals(-1, SkillCurve.levelForNeeded(51, 0.5));
        assertEquals(5141173, MiningTab.number("5,141,173.2").orElseThrow());
    }
}
