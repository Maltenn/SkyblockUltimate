package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SweepCurveTest {
    private final SweepCurve model = new SweepCurve();

    @Test
    void documented() {
        // 3.21 ln(98.645) - 1.441 = 13.298. At 50 Mangrove uses ln(9.014), giving 0.711.
        double[][] cases = {{50, 11.0284, .71095}, {100, 13.2978, 6.94921}, {150, 14.614, 8.9867}};
        for (var c : cases) {
            assertEquals(c[1], SweepCurve.expected("fig", c[0]).orElseThrow(), .0001);
            assertEquals(c[2], SweepCurve.expected("mangrove", c[0]).orElseThrow(), .0001);
        }
        for (String type : new String[]{"fig", "mangrove", "oak"}) {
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
        assertTrue(SweepCurve.nextLog("helix", 50).isEmpty());
        assertEquals(4, SweepCurve.withPenalties(8, false, true));
        assertEquals(4, SweepCurve.withPenalties(8, true, false));
        assertEquals(2, SweepCurve.withPenalties(8, true, true));
    }

    @Test
    void residualsAndInterpolation() {
        assertEquals("documented", model.estimate("fig", 100).confidence());
        model.observe("fig", 100, 13.3);
        model.observe("fig", 150, 14.9);
        assertEquals("confirmed", model.estimate("fig", 100).confidence());
        model.observe("fig", 100.04, 10);
        model.observe("fig", 150, 12);
        var middle = model.estimate("fig", 125);
        assertEquals("observed", middle.confidence());
        assertEquals(11, middle.logs().orElseThrow());
        assertEquals(3.2978, middle.mismatch(), .0001);
        assertEquals(11.0284 - (3.2978 + 2.614) / 2, model.estimate("fig", 50).logs().orElseThrow(), .0001);
    }

    @Test
    void samplesOnlyAndPersistence() {
        assertTrue(model.estimate("helix", 5).logs().isEmpty());
        for (int i = 0; i <= 40; i++) model.observe("helix", i, i * 2);
        model.observe("helix", 1.03, 3);
        var restored = new SweepCurve();
        restored.restore("junk;fig,NaN,1;x,y,z;" + model.saved());
        assertEquals(40, restored.saved().split(";").length);
        assertTrue(restored.estimate("helix", 0).logs().isEmpty());
        assertEquals(3, restored.estimate("helix", 1).logs().orElseThrow());
        assertEquals(3.5, restored.estimate("helix", 1.5).logs().orElseThrow());
        assertEquals("unknown", restored.estimate("helix", 41).confidence());
    }
}
