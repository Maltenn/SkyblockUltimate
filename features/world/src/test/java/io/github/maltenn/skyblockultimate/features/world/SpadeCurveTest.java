package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.SpadeCurve.Fit;
import java.lang.management.ManagementFactory;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class SpadeCurveTest {
    static final Vec3 START = new Vec3(.5, 72, .5);

    static List<Vec3> sample(SpadeCurve curve, Vec3 end, int count) {
        double n = curve.steps(end);
        return IntStream.range(0, count).mapToObj(i -> {
            Vec3 p = curve.at(end, i / n);
            return new Vec3((float) p.x(), (float) p.y(), (float) p.z());
        }).toList();
    }

    @Test
    void roundedTrails() {
        int early = 0;
        for (Fit goal : List.of(new Fit(0, 71, 12), new Fit(0, 71, 180),
                new Fit(40, 91, 90), new Fit(-50, 56, 85))) {
            for (Vec3 look : List.of(TrailFit.lookFromAngles(0, 0), TrailFit.lookFromAngles(150, 0),
                    TrailFit.lookFromAngles(0, -60))) {
                var curve = new SpadeCurve(START, look);
                var points = sample(curve, goal.top(), 3);
                assertTrue(curve.fits(points.subList(0, 1)).isEmpty());
                if (curve.fits(points.subList(0, 2)).equals(List.of(goal))) early++;
                assertEquals(List.of(goal), curve.fits(points), points.toString());
                for (int delta : List.of(-1, 1)) {
                    assertTrue(curve.error(points, goal.x() + delta, goal.y(), goal.z()) > SpadeCurve.TOLERANCE);
                    assertTrue(curve.error(points, goal.x(), goal.y() + delta, goal.z()) > SpadeCurve.TOLERANCE);
                    assertTrue(curve.error(points, goal.x(), goal.y(), goal.z() + delta) > SpadeCurve.TOLERANCE);
                }
            }
        }
        assertTrue(early > 6);
    }

    @Test
    void rejectsWrongLookAndImpossibleEnds() {
        var curve = new SpadeCurve(START, new Vec3(0, 0, 1));
        var other = new SpadeCurve(START, new Vec3(1, 0, 0));
        assertTrue(other.fits(sample(curve, START.add(0, 0, 80), 3)).isEmpty());
        for (Vec3 end : List.of(START.add(0, 0, 600), START.add(0, -61, 0), START.add(0, 200, 10)))
            assertTrue(curve.fits(sample(curve, end, 3)).isEmpty());
    }

    @Test
    void thirtyFitsWithinBudget() {
        var curve = new SpadeCurve(START, new Vec3(0, 0, 1));
        var points = sample(curve, START.add(0, 0, 180), 30);
        long best = Long.MAX_VALUE;
        // This thread's own time, so other programs do not count. A busy computer gets more rounds, not a larger limit.
        // Ten times thirty fits a round: some systems count thread time in steps of 16 ms.
        var thread = ManagementFactory.getThreadMXBean();
        for (int round = 0; round < 3 || round < 30 && best >= 20_000_000; round++) {
            long before = thread.getCurrentThreadCpuTime();
            for (int i = 0; i < 300; i++) assertEquals(1, curve.fits(points.subList(0, Math.max(2, i % 30 + 1))).size());
            best = Math.min(best, (thread.getCurrentThreadCpuTime() - before) / 10);
        }
        assertTrue(best < 20_000_000, "30 fits took " + best + " ns");
    }
}
