package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class ViewConeTest {
    /** A usual window: 70 degrees high, 16 by 9. */
    private static final double HEIGHT = Math.tan(Math.toRadians(35)), WIDTH = HEIGHT * 16 / 9;

    private static ViewCone south() {
        var cone = new ViewCone();
        cone.look(0, 64, 0, 0, 0, 1, WIDTH, HEIGHT);
        return cone;
    }

    @Test
    void seesEverythingUntilItKnowsTheLook() {
        var cone = new ViewCone();
        assertTrue(cone.sees(0, 64, -50, 1));
        cone.look(0, 64, 0, 0, 0, 1, WIDTH, HEIGHT);
        assertFalse(cone.sees(0, 64, -50, 1));
        cone.open();
        assertTrue(cone.sees(0, 64, -50, 1));
    }

    @Test
    void aViewItCannotJudgeSeesEverything() {
        var cone = new ViewCone();
        cone.look(0, 64, 0, 0, 0, 1, 6, 4);
        assertTrue(cone.sees(0, 64, -50, 1));
        cone.look(0, 64, 0, 0, 0, 1, Double.NaN, HEIGHT);
        assertTrue(cone.sees(0, 64, -50, 1));
        assertTrue(south().sees(Double.NaN, 64, 0, 1));
    }

    @Test
    void leavesOutWhatIsBehindOrFarBeside() {
        var cone = south();
        assertTrue(cone.sees(0, 64, 50, 1));
        assertTrue(cone.sees(30, 80, 30, 1));
        assertFalse(cone.sees(0, 64, -5, 1));
        assertFalse(cone.sees(50, 64, 0, 1));
        assertTrue(cone.sees(0, 64, -5, 6), "a wide shape around the player");
    }

    @Test
    void aLongLinePastThePlayerIsSeen() {
        var cone = south();
        assertTrue(cone.sees(3, 63, -200, 3, 63, 200, .5));
        assertTrue(cone.sees(3, 63, -300, 3, 63, 4, .5));
        assertFalse(cone.sees(3, 63, -300, 3, 63, -8, .5));
        // A beam 380 blocks high, behind the player and in front.
        assertFalse(cone.sees(0, -60, -60, 0, 320, -60, .5));
        assertTrue(cone.sees(0, -60, 60, 0, 320, 60, .5));
    }

    /** Anything inside the picture is seen, also while a hit tilts it, whatever way the player looks. */
    @Test
    void neverLosesAPointOfThePicture() {
        var random = new Random(7);
        var cone = new ViewCone();
        for (int i = 0; i < 200_000; i++) {
            double yaw = random.nextDouble() * Math.TAU, pitch = (random.nextDouble() - .5) * Math.PI;
            double[] look = {Math.cos(pitch) * Math.sin(yaw), Math.sin(pitch), Math.cos(pitch) * Math.cos(yaw)};
            double[] right = {Math.cos(yaw), 0, -Math.sin(yaw)};
            double[] up = {look[1] * right[2] - look[2] * right[1], look[2] * right[0] - look[0] * right[2],
                    look[0] * right[1] - look[1] * right[0]};
            double depth = .05 + random.nextDouble() * 200;
            double across = (random.nextDouble() * 2 - 1) * WIDTH * depth, high = (random.nextDouble() * 2 - 1) * HEIGHT * depth;
            // The drawn picture is tilted by up to 14 degrees around any level axis.
            double turn = random.nextDouble() * Math.TAU, tilt = Math.toRadians(14) * (random.nextDouble() * 2 - 1);
            double[] axis = {Math.cos(turn), 0, Math.sin(turn)};
            double[] point = rotate(new double[] {across, high, depth}, axis, tilt);
            cone.look(10, 70, -4, look[0], look[1], look[2], WIDTH, HEIGHT);
            double[] at = new double[3];
            for (int k = 0; k < 3; k++) at[k] = right[k] * point[0] + up[k] * point[1] + look[k] * point[2];
            assertTrue(cone.sees(10 + at[0], 70 + at[1], -4 + at[2], 0));
        }
    }

    private static double[] rotate(double[] v, double[] k, double angle) {
        double cos = Math.cos(angle), sin = Math.sin(angle);
        double dot = (v[0] * k[0] + v[1] * k[1] + v[2] * k[2]) * (1 - cos);
        return new double[] {v[0] * cos + (k[1] * v[2] - k[2] * v[1]) * sin + k[0] * dot,
                v[1] * cos + (k[2] * v[0] - k[0] * v[2]) * sin + k[1] * dot,
                v[2] * cos + (k[0] * v[1] - k[1] * v[0]) * sin + k[2] * dot};
    }
}
