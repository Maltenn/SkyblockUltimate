package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** Made-up distances. The order alone. */
class WalkRoundTest {
    private static final double NO = Double.POSITIVE_INFINITY;

    private static List<Integer> order(double[] start, double[][] leg, Integer... before) {
        return WalkRound.order(start, leg, IntStream.range(0, start.length).toArray(), List.of(before));
    }

    private static double[][] line(double... at) {
        double[][] leg = new double[at.length][at.length];
        for (int a = 0; a < at.length; a++) for (int b = 0; b < at.length; b++) leg[a][b] = Math.abs(at[a] - at[b]);
        return leg;
    }

    private static double[] from(double here, double... at) { return Arrays.stream(at).map(x -> Math.abs(x - here)).toArray(); }

    private static double length(double[] start, double[][] leg, List<Integer> order) {
        double sum = start[order.getFirst()];
        for (int i = 1; i < order.size(); i++) sum += leg[order.get(i - 1)][order.get(i)];
        return sum;
    }

    @Test
    void leavesNoStragglerBehind() {
        // The nearest is on the right, but then the one on the left costs the whole way back.
        double[] at = {10, 50, 100, 150, -12};
        assertEquals(List.of(4, 0, 1, 2, 3), order(from(0, at), line(at)));
        assertEquals(List.of(), order(new double[] {NO, NO}, line(0, 1)));
        assertEquals(List.of(0), order(new double[] {5}, line(0)));
    }

    @Test
    void closeToTheBestOrder() {
        var random = new Random(5);
        for (int round = 0; round < 40; round++) {
            int n = 7;
            double[][] leg = new double[n][n];
            double[] start = new double[n];
            // Places on a hillside: up costs more than down.
            double[] x = random.doubles(n, 0, 200).toArray(), y = random.doubles(n, 0, 200).toArray();
            for (int a = 0; a < n; a++) {
                start[a] = Math.hypot(x[a], y[a]);
                for (int b = 0; b < n; b++) leg[a][b] = Math.hypot(x[a] - x[b], y[a] - y[b]) + Math.max(0, y[b] - y[a]) / 2;
            }
            var order = order(start, leg);
            assertEquals(n, new HashSet<>(order).size());
            assertTrue(length(start, leg, order) <= best(start, leg, -1, 0) * 1.05);
        }
    }

    private static double best(double[] start, double[][] leg, int from, int seen) {
        double least = seen == (1 << start.length) - 1 ? 0 : NO;
        for (int i = 0; i < start.length; i++) {
            if ((seen >> i & 1) == 0) least = Math.min(least, (from < 0 ? start[i] : leg[from][i]) + best(start, leg, i, seen | 1 << i));
        }
        return least;
    }

    /** 1 is a pit right here, 3 a second one, 4 has no way at all. */
    @Test
    void aPlaceWithoutAWayBackWaitsForTheRest() {
        double[] at = {40, 2, 80, 60, 5};
        double[][] leg = line(at);
        for (int pit : new int[] {1, 3}) Arrays.fill(leg[pit], NO);
        for (double[] row : leg) row[4] = NO;
        Arrays.fill(leg[4], NO);
        double[] start = from(0, at);
        start[4] = NO;
        // After one pit there is no way to the other: the next order begins there.
        assertEquals(List.of(0, 2, 3), order(start, leg));
        assertEquals(List.of(0, 2, 3), order(start, leg, 1, 0, 2, 3), "also when the pit was next");
    }

    @Test
    void oneDirectionIsUsed() {
        // A slide from 0 to 1 to 2, and a long way round back up.
        double[][] leg = {{0, 5, 10}, {200, 0, 5}, {200, 200, 0}};
        assertEquals(List.of(0, 1, 2), order(new double[] {30, 10, 10}, leg));
    }

    @Test
    void whatIsFollowedStaysFirstUnlessMuchIsSaved() {
        double[] at = {-20, 30, 60};
        assertEquals(0, order(from(0, at), line(at)).getFirst());
        assertEquals(List.of(1, 2, 0), order(from(10, at), line(at), 1, 2, 0), "a little longer, but no change of mind");
        double[] far = {-20, 300, 600};
        assertEquals(0, order(from(0, far), line(far), 1, 2, 0).getFirst());
        assertEquals(new HashSet<>(List.of(0, 1, 2)), new HashSet<>(order(from(0, at), line(at), 1)), "new places join");
    }
}
