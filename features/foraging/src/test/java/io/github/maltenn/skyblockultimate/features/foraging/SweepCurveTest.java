package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SweepCurveTest {
    private final SweepCurve model = new SweepCurve();

    @Test
    void documented() {
        // docs/game/guides/foraging.md: Sweep for Fig, Mangrove and Helix.
        int[][] cases = {{1, 7, 50, 150}, {3, 11, 60, 170}, {5, 21, 90, 230}, {8, 42, 155, 380}, {10, 62, 230, 540},
                {12, 86, 330, 740}, {15, 134, 555, 1190}, {20, 234, 1055, 2190}};
        String[] trees = {"fig", "mangrove", "helix"};
        for (int[] c : cases) {
            for (int i = 0; i < trees.length; i++) {
                assertEquals(c[0], SweepCurve.expected(trees[i], c[i + 1]).orElseThrow());
                assertEquals(c[0] - 1, SweepCurve.expected(trees[i], c[i + 1] - .1).orElseThrow());
                assertEquals(c[i + 1], SweepCurve.threshold(trees[i], c[0]).orElseThrow());
            }
        }
        for (String tree : trees) {
            assertEquals(20, SweepCurve.expected(tree, 5000).orElseThrow());
            assertTrue(SweepCurve.nextLog(tree, 5000).isEmpty());
        }
        assertEquals(740, SweepCurve.nextLog("helix", 731).orElseThrow());
        assertTrue(SweepCurve.branch("fig", 5.0) && SweepCurve.branch("mangrove", 25.0));
        assertFalse(SweepCurve.branch("fig", 10.0) || SweepCurve.branch("fig", null) || SweepCurve.branch("oak", 0.0));
        for (String type : new String[]{"fig", "mangrove", "helix", "oak"}) {
            assertEquals(0, SweepCurve.expected(type, -1).orElseThrow());
            for (double x : new double[]{0, 20.2, 100}) {
                var next = SweepCurve.nextLog(type, x);
                if (type.equals("oak") && x >= 35) assertTrue(next.isEmpty());
                else assertEquals(Math.floor(SweepCurve.expected(type, x).orElseThrow()) + 1,
                        SweepCurve.expected(type, next.orElseThrow()).orElseThrow(), 1e-8);
            }
        }
        assertEquals(0, SweepCurve.expected("mangrove", 42).orElseThrow());
        assertEquals(35, SweepCurve.expected("dark_oak", 42).orElseThrow());
        assertTrue(SweepCurve.nextLog("palm", 50).isEmpty());
        assertEquals(4, SweepCurve.withPenalties(8, false, true));
        assertEquals(4, SweepCurve.withPenalties(8, true, false));
        assertEquals(2, SweepCurve.withPenalties(8, true, true));
    }

    @Test
    void residualsAndInterpolation() {
        assertEquals("documented", model.estimate("fig", 100).confidence());
        model.observe("fig", 100, 12);
        model.observe("fig", 150, 15);
        assertEquals("confirmed", model.estimate("fig", 100).confidence());
        model.observe("fig", 100.04, 10);
        model.observe("fig", 150, 12);
        var middle = model.estimate("fig", 125);
        assertEquals("observed", middle.confidence());
        assertEquals(11, middle.logs().orElseThrow());
        assertEquals(3, middle.mismatch());
        assertEquals(9 - (2 + 3) / 2.0, model.estimate("fig", 50).logs().orElseThrow());
    }

    @Test
    void samplesOnlyAndPersistence() {
        assertTrue(model.estimate("willow", 5).logs().isEmpty());
        for (int i = 0; i <= 40; i++) model.observe("willow", i, i * 2);
        model.observe("willow", 1.03, 3);
        var restored = new SweepCurve();
        restored.restore("junk;fig,NaN,1;x,y,z;" + model.saved());
        assertEquals(40, restored.saved().split(";").length);
        assertTrue(restored.estimate("willow", 0).logs().isEmpty());
        assertEquals(3, restored.estimate("willow", 1).logs().orElseThrow());
        assertEquals(3.5, restored.estimate("willow", 1.5).logs().orElseThrow());
        assertEquals("unknown", restored.estimate("willow", 41).confidence());
    }
}
