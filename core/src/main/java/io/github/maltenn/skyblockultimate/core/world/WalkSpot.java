package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Arrays;

/** Known ground beside one place: where a way to it can end, and where the next one begins. */
final class WalkSpot {
    /** A way that ends further away does not lead there. */
    private static final double ENDS = 6;

    /** Walked places, mapped places and mapped steps, each with the blocks left from there. */
    int[] own = new int[8], mapped = new int[8];
    double[] ownLeft = new double[8], mappedLeft = new double[8];
    final MappedWays.Near steps = new MappedWays.Near();
    final double[] stepLeft = new double[4];
    /** Blocks to the nearest of them. */
    double nearest = Double.POSITIVE_INFINITY;

    WalkSpot(WalkGraph graph, MappedGround ground, Vec3 at) { this(graph, ground, at, ENDS); }

    /** @param most blocks from the place to the end of a way that still leads there */
    WalkSpot(WalkGraph graph, MappedGround ground, Vec3 at, double most) {
        int count = 0;
        for (int n = 0; n < graph.size(); n++) {
            double left = graph.distance(n, at.x(), at.y(), at.z());
            if (left > most) continue;
            if (count == own.length) {
                own = Arrays.copyOf(own, count * 2);
                ownLeft = Arrays.copyOf(ownLeft, count * 2);
            }
            own[count] = n;
            ownLeft[count++] = left;
            nearest = Math.min(nearest, left);
        }
        own = Arrays.copyOf(own, count);
        count = 0;
        if (ground != null) {
            var ways = ground.ways;
            for (int n = 0; n < ways.size(); n++) {
                double left = ways.distance(n, at.x(), at.y(), at.z());
                if (left > most) continue;
                if (count == mapped.length) {
                    mapped = Arrays.copyOf(mapped, count * 2);
                    mappedLeft = Arrays.copyOf(mappedLeft, count * 2);
                }
                mapped[count] = n;
                mappedLeft[count++] = left;
                nearest = Math.min(nearest, left);
            }
            ways.near(at.x(), at.y(), at.z(), WalkSearch.THERE, WalkSearch.THERE, steps);
            for (int i = 0; i < steps.count; i++) {
                double up = ways.y(steps.step[i], steps.along[i]) - at.y();
                stepLeft[i] = Math.sqrt(steps.beside[i] * steps.beside[i] + up * up);
                boolean open = ground.open(steps.step[i]) || ground.open(ways.twin(steps.step[i]));
                if (open) nearest = Math.min(nearest, stepLeft[i]);
            }
        }
        mapped = Arrays.copyOf(mapped, count);
    }

    boolean known() { return nearest < Double.POSITIVE_INFINITY; }
}
