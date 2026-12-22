package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class TrailFitTest {
    @Test
    void polynomial() {
        List<Vec3> points = IntStream.range(0, 8).mapToObj(i -> new Vec3(i*i*i, i*i, 7 - i)).toList();
        assertTrue(TrailFit.cubic(points.subList(0, 3)).isEmpty());
        var fit = TrailFit.cubic(points).orElseThrow();
        assertEquals(0, fit.at(9).distanceTo(new Vec3(729, 81, -2)), 1e-9);
        assertEquals(0, fit.tangent(2).distanceTo(new Vec3(12, 4, -1)), 1e-9);
        assertEquals(0, fit.rms(), 1e-9);
    }

    @Test
    void noisyExtrapolation() {
        var curve = new SpadeCurve(SpadeCurveTest.START, new Vec3(0, 0, 1));
        Vec3 end = SpadeCurveTest.START.add(0, 0, 120);
        double n = curve.steps(end);
        var points = IntStream.range(0, 30).mapToObj(i ->
                curve.at(end, i / n).add((i % 2 == 0 ? .05 : -.05), 0, 0)).toList();
        var fit = TrailFit.cubic(points).orElseThrow();
        double index = 15 / fit.tangent(0).distanceTo(new Vec3(0, 0, 0));
        assertTrue(fit.at(index).distanceTo(end) <= Math.clamp(Math.round(fit.rms() * index / 30) + 2, 2, 12),
                fit.at(index).toString());
    }

    @Test
    void farTrailWithBalancedNoise() {
        var curve = new SpadeCurve(SpadeCurveTest.START, new Vec3(0, 0, 1));
        Vec3 end = SpadeCurveTest.START.add(0, 0, 180);
        double n = curve.steps(end);
        var points = IntStream.range(0, 30).mapToObj(i ->
                curve.at(end, i / n).add((i % 4 < 2 ? .05 : -.05), 0, 0)).toList();
        var fit = TrailFit.cubic(points).orElseThrow();
        double index = 15 / fit.tangent(0).distanceTo(new Vec3(0, 0, 0));
        assertTrue(fit.at(index).distanceTo(end) <= Math.clamp(Math.round(fit.rms() * index / 30) + 2, 2, 12));
    }

    @Test
    void residualRadiusIsAnEstimateForAlternatingNoise() {
        var curve = new SpadeCurve(SpadeCurveTest.START, new Vec3(0, 0, 1));
        Vec3 end = SpadeCurveTest.START.add(0, 0, 180);
        double n = curve.steps(end);
        var points = IntStream.range(0, 30).mapToObj(i ->
                curve.at(end, i / n).add(i % 2 == 0 ? .05 : -.05, 0, 0)).toList();
        var fit = TrailFit.cubic(points).orElseThrow();
        double index = 15 / fit.tangent(0).distanceTo(new Vec3(0, 0, 0));
        // A small residual can be amplified by extrapolating over three times the sample span.
        assertEquals(2, Math.clamp(Math.round(fit.rms() * index / 30) + 2, 2, 12));
        assertEquals(4.44, fit.at(index).distanceTo(end), .02);
    }

    @Test
    void pitch() {
        for (int pitch = -80; pitch <= 80; pitch++) {
            Vec3 look = TrailFit.lookFromAngles(130, pitch);
            Vec3 d = new Vec3(4 * look.x(), 4 * look.y() + 3, 4 * look.z());
            assertEquals(pitch, TrailFit.pitchFromTangent(d, 3), 1e-9);
        }
    }
}
