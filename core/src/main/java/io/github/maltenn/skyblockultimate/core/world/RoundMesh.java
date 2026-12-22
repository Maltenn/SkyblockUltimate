package io.github.maltenn.skyblockultimate.core.world;

import java.util.ArrayList;
import java.util.List;

/** The unit circle and ball behind {@code Shape.Round}, worked out once and scaled when drawn. */
public final class RoundMesh {
    /** Rings of latitude above and below the middle, as angles. */
    private static final double[] LATITUDES = {-Math.PI / 4, 0, Math.PI / 4};
    /** Full circles through both poles. */
    private static final int MERIDIANS = 4;
    private static final int SEGMENTS = 48;

    /** The disc's edge, x and z in turn, without repeating the first point. */
    private static final double[] EDGE = edge();
    /** Closed lines of the ball: x, y and z in turn, the last point equal to the first. */
    private static final List<double[]> BALL = ball();

    private RoundMesh() {
    }

    public static int segments() {
        return SEGMENTS;
    }

    public static double edgeX(int point) {
        return EDGE[point % SEGMENTS * 2];
    }

    public static double edgeZ(int point) {
        return EDGE[point % SEGMENTS * 2 + 1];
    }

    public static int loops() {
        return BALL.size();
    }

    /** One line of the ball. Read only. */
    public static double[] loop(int index) {
        return BALL.get(index);
    }

    private static double[] edge() {
        var points = new double[SEGMENTS * 2];
        for (int i = 0; i < SEGMENTS; i++) {
            double angle = Math.TAU * i / SEGMENTS;
            points[i * 2] = Math.cos(angle);
            points[i * 2 + 1] = Math.sin(angle);
        }
        return points;
    }

    private static List<double[]> ball() {
        var loops = new ArrayList<double[]>();
        for (double latitude : LATITUDES) {
            var loop = new double[(SEGMENTS + 1) * 3];
            for (int i = 0; i <= SEGMENTS; i++) {
                int at = i % SEGMENTS * 2;
                loop[i * 3] = EDGE[at] * Math.cos(latitude);
                loop[i * 3 + 1] = Math.sin(latitude);
                loop[i * 3 + 2] = EDGE[at + 1] * Math.cos(latitude);
            }
            loops.add(loop);
        }
        for (int m = 0; m < MERIDIANS; m++) {
            double turn = Math.PI * m / MERIDIANS;
            var loop = new double[(SEGMENTS + 1) * 3];
            for (int i = 0; i <= SEGMENTS; i++) {
                int at = i % SEGMENTS * 2;
                loop[i * 3] = EDGE[at] * Math.cos(turn);
                loop[i * 3 + 1] = EDGE[at + 1];
                loop[i * 3 + 2] = EDGE[at] * Math.sin(turn);
            }
            loops.add(loop);
        }
        return List.copyOf(loops);
    }
}
