package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The shortest order to visit a few places in, when the way back may cost more than the way there. */
final class RouteOrder {
    static final int MOST = 10;
    /** Kept between calls: a round is asked for again whenever the player leaves the way. */
    private static final ThreadLocal<double[]> REST = ThreadLocal.withInitial(() -> new double[(1 << MOST) * MOST]);

    @FunctionalInterface
    interface Cost { double between(int from, int to); }

    /**
     * Whole length of the best round for every place it could begin with. Beyond {@link #MOST} places only the
     * nearest ones count, and the others are infinitely far.
     *
     * @param start from the player to each place
     */
    static double[] totals(double[] start, Cost cost) {
        var near = new ArrayList<Integer>();
        for (int i = 0; i < start.length; i++) near.add(i);
        if (near.size() > MOST) {
            near.sort((a, b) -> Double.compare(start[a], start[b]));
            near.subList(MOST, near.size()).clear();
        }
        double[] totals = new double[start.length];
        Arrays.fill(totals, Double.POSITIVE_INFINITY);
        int n = near.size();
        var step = new double[n][n];
        for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) if (i != j) step[i][j] = cost.between(near.get(i), near.get(j));
        // Rest of the round after standing at i with this set still open, at open * n + i.
        double[] rest = REST.get();
        Arrays.fill(rest, 0, n, 0);
        for (int open = 1; open < 1 << n; open++) {
            for (int i = 0; i < n; i++) {
                if ((open >> i & 1) != 0) continue;
                double best = Double.POSITIVE_INFINITY;
                for (int j = 0; j < n; j++) if ((open >> j & 1) != 0) best = Math.min(best, step[i][j] + rest[(open & ~(1 << j)) * n + j]);
                rest[open * n + i] = best;
            }
        }
        for (int i = 0; i < n; i++) totals[near.get(i)] = start[near.get(i)] + rest[((1 << n) - 1 & ~(1 << i)) * n + i];
        return totals;
    }

    static int first(double[] totals) {
        int best = -1;
        for (int i = 0; i < totals.length; i++) if (best < 0 || totals[i] < totals[best]) best = i;
        return best;
    }

    /** For tests and small lists: the places in order. */
    static List<Integer> round(double[] start, Cost cost) {
        var left = new ArrayList<Integer>();
        for (int i = 0; i < start.length; i++) left.add(i);
        var order = new ArrayList<Integer>();
        double[] from = start;
        while (!left.isEmpty()) {
            double[] now = new double[left.size()];
            for (int i = 0; i < now.length; i++) now[i] = from[left.get(i)];
            var places = List.copyOf(left);
            int next = left.remove(first(totals(now, (a, b) -> cost.between(places.get(a), places.get(b)))));
            order.add(next);
            from = new double[start.length];
            for (int i : left) from[i] = cost.between(next, i);
        }
        return order;
    }
}
