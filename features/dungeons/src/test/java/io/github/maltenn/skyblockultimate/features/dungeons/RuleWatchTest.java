package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.PaneSolverTest.grid;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class RuleWatchTest {
    @Test
    void singleCenterEdgeCornerAndNoise() {
        var blank = grid(3, 3, 0, -1);
        assertEquals(PaneRule.SINGLE, RuleWatch.evidence(blank, grid(3, 3, 1, -1)).orElseThrow());
        for (int cross : List.of(0b010_111_010, 0b000_010_111, 0b000_001_011)) {
            assertEquals(PaneRule.CROSS, RuleWatch.evidence(blank, grid(3, 3, cross, -1)).orElseThrow());
        }
        assertTrue(RuleWatch.evidence(blank, blank).isEmpty());
        assertTrue(RuleWatch.evidence(blank, grid(3, 3, 257, -1)).isEmpty());
        assertTrue(RuleWatch.evidence(grid(3, 3, 511, -1), blank).isEmpty());
        assertTrue(RuleWatch.evidence(grid(3, 3, 0, 1), grid(3, 3, 1, 2)).isEmpty());
    }
}
