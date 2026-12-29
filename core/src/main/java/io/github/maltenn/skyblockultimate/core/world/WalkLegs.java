package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * What it costs to walk from each of several places to each other one: one search over the known ground per place.
 * Worked out on the worker from a copy of that ground, then never changed.
 */
final class WalkLegs {
    /** Newly walked places, about 200 blocks of path, after which the distances are worked out again. */
    private static final int LEARNED = 64;

    private final long epoch;
    private final int trims, size;
    private final Map<Vec3, Integer> index = new HashMap<>();
    private final WalkSpot[] spots;
    private final double[][] cost;

    private WalkLegs(long epoch, WalkGraph graph, int count) {
        this.epoch = epoch;
        trims = graph.trims();
        size = graph.size();
        spots = new WalkSpot[count];
        cost = new double[count][];
    }

    /** @param dropped whether nobody waits for it any more. Null then */
    static WalkLegs measure(long epoch, WalkGraph graph, MappedGround ground, List<Vec3> places, BooleanSupplier dropped) {
        var legs = new WalkLegs(epoch, graph, places.size());
        for (int i = 0; i < places.size(); i++) {
            legs.index.put(places.get(i), i);
            legs.spots[i] = new WalkSpot(graph, ground, places.get(i));
        }
        var search = new WalkSearch();
        for (int i = 0; i < places.size(); i++) {
            if (dropped.getAsBoolean()) return null;
            if (legs.spots[i].known()) legs.cost[i] = search.reach(graph, ground, legs.spots[i], legs.spots);
            else Arrays.fill(legs.cost[i] = new double[places.size()], Double.POSITIVE_INFINITY);
        }
        return legs;
    }

    /** Whether they still hold for these places. */
    boolean serve(long now, WalkGraph graph, List<Vec3> places) {
        return epoch == now && trims == graph.trims() && graph.size() <= size + LEARNED && index.keySet().containsAll(places);
    }

    boolean known(Vec3 place) { return spots[index.get(place)].known(); }

    WalkSpot[] spots(List<Vec3> places) {
        return places.stream().map(p -> spots[index.get(p)]).toArray(WalkSpot[]::new);
    }

    /**
     * A good order over these places, as {@link WalkRound#order}.
     *
     * @param seen for some places, the blocks to each other one over the ground itself, else null
     */
    List<Integer> order(double[] start, List<Vec3> places, List<Integer> before, double[][] seen) {
        int[] row = new int[places.size()], same = new int[row.length];
        for (int i = 0; i < row.length; i++) {
            row[i] = index.get(places.get(i));
            same[i] = i;
        }
        double[][] legs = new double[row.length][row.length];
        for (int i = 0; i < row.length; i++) {
            for (int j = 0; j < row.length; j++) legs[i][j] = cost[row[i]][row[j]];
        }
        for (int i = 0; i < row.length; i++) {
            if (seen[i] == null) continue;
            for (int j = 0; j < row.length; j++) {
                if (seen[i][j] < Double.POSITIVE_INFINITY) legs[i][j] = seen[i][j];
                // Known ways say nothing of the way back to a place beside them. It is taken for as long.
                if (!spots[row[i]].known() && seen[j] == null) legs[j][i] = Math.min(legs[j][i], seen[i][j]);
            }
        }
        return WalkRound.order(start, legs, same, before);
    }
}
