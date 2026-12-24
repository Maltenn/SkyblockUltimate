package io.github.maltenn.skyblockultimate.core.world;

import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * An order to visit places in, by walking distance. A good one, not a proven shortest one: nearest first, then parts
 * are turned round or moved as long as that saves something.
 */
final class WalkRound {
    /** An order that is followed keeps its first place unless another beginning saves this many blocks. */
    static final double KEEP = 30;
    /** Stands for "no way", only between two places that both have none back. */
    private static final double NONE = 1e6;
    private static final int MOVED = 3;
    /** Tries to get out of a poor local best, for a first order only, and the longest part swapped in one. */
    private static final int SHAKES = 100, PART = 12;

    private final double[] start;
    private final double[][] leg;
    private final int[] row;
    /** Places a way leads to, by group, and where each group ends. */
    private final int[] open, ends;
    private int groups;
    /** The group that is put in order: at 0 what comes before it (-1 for the player), then its places. */
    private final int[] at;
    private int last;
    /** Up to each position: the way there, and the same way back. */
    private final double[] forth, back;

    private WalkRound(double[] start, double[][] leg, int[] row) {
        this.start = start;
        this.leg = leg;
        this.row = row;
        int count = 0;
        int[] all = new int[start.length];
        for (int i = 0; i < start.length; i++) if (start[i] < Double.POSITIVE_INFINITY) all[count++] = i;
        open = Arrays.copyOf(all, count);
        ends = new int[count];
        at = new int[count + 1];
        forth = new double[count + 1];
        back = new double[count + 1];
        group();
    }

    /**
     * @param start from the player to each place, infinite without a way
     * @param leg from each row to each other
     * @param row by place
     * @param before the order followed until now, or empty
     * @return without the places that no way leads to
     */
    static List<Integer> order(double[] start, double[][] leg, int[] row, List<Integer> before) {
        var round = new WalkRound(start, leg, row);
        if (round.open.length == 0) return List.of();
        int[] kept = before.stream().mapToInt(i -> i).filter(i -> start[i] < Double.POSITIVE_INFINITY).toArray();
        int[] best = round.over(new int[0], false, kept.length == 0);
        if (kept.length > 0) {
            int[] other = round.over(kept, false, false);
            if (round.length(other) < round.length(best)) best = other;
            if (round.inFirst(kept[0])) {
                other = round.over(kept, true, false);
                if (round.length(other) <= round.length(best) + KEEP) best = other;
            }
        }
        // Behind a place without a way back nothing follows: the next order begins there.
        int end = 1;
        while (end < best.length && round.way(best[end - 1], best[end]) < Double.POSITIVE_INFINITY) end++;
        return Arrays.stream(best, 0, end).boxed().toList();
    }

    /**
     * Places that lead on to more others come first, so nobody has to climb out of a pit while the rest is open. From
     * a place in a later group no way leads back to an earlier one.
     */
    private void group() {
        long[] keys = new long[open.length];
        for (int i = 0; i < keys.length; i++) {
            int leads = 0;
            for (int other : open) if (way(open[i], other) < Double.POSITIVE_INFINITY) leads++;
            keys[i] = (long) (open.length - leads) << 32 | open[i];
        }
        Arrays.sort(keys);
        for (int i = 0; i < keys.length; i++) {
            open[i] = (int) keys[i];
            if (i > 0 && keys[i] >> 32 != keys[i - 1] >> 32) ends[groups++] = i;
        }
        if (keys.length > 0) ends[groups++] = keys.length;
    }

    private boolean inFirst(int place) { return has(open, 0, ends[0], place); }

    private static boolean has(int[] places, int from, int to, int place) {
        for (int i = from; i < to; i++) if (places[i] == place) return true;
        return false;
    }

    private double way(int from, int to) { return from == to ? 0 : leg[row[from]][row[to]]; }

    private double cost(int from, int to) {
        double blocks = from < 0 ? start[to] : leg[row[from]][row[to]];
        return blocks == Double.POSITIVE_INFINITY ? NONE : blocks;
    }

    private double length(int[] order) {
        double sum = 0;
        for (int i = 0; i < order.length; i++) sum += cost(i == 0 ? -1 : order[i - 1], order[i]);
        return sum;
    }

    private int[] over(int[] before, boolean keep, boolean shake) {
        int[] order = new int[open.length];
        at[0] = -1;
        for (int g = 0, begin = 0; g < groups; begin = ends[g++]) {
            int end = ends[g], count = 0;
            last = end - begin;
            for (int place : before) if (has(open, begin, end, place)) at[++count] = place;
            if (count == 0) nearest(begin, end);
            else for (int i = begin; i < end; i++) if (!has(before, 0, before.length, open[i])) insert(open[i], ++count);
            improve(keep && g == 0);
            if (shake) shake();
            System.arraycopy(at, 1, order, begin, last);
            at[0] = at[last];
        }
        return order;
    }

    /** To the place at a position; nothing follows the last one. */
    private double next(int from, int position) { return position <= last ? cost(from, at[position]) : 0; }

    private void nearest(int begin, int end) {
        System.arraycopy(open, begin, at, 1, end - begin);
        for (int i = 1; i <= last; i++) {
            int best = i;
            for (int j = i + 1; j <= last; j++) if (cost(at[i - 1], at[j]) < cost(at[i - 1], at[best])) best = j;
            int place = at[best];
            at[best] = at[i];
            at[i] = place;
        }
    }

    /** Where it costs least, but not before the first place. */
    private void insert(int place, int count) {
        int best = count;
        double least = cost(at[count - 1], place);
        for (int i = 2; i < count; i++) {
            double more = cost(at[i - 1], place) + cost(place, at[i]) - cost(at[i - 1], at[i]);
            if (more < least) {
                least = more;
                best = i;
            }
        }
        System.arraycopy(at, best, at, best + 1, count - best);
        at[best] = place;
    }

    private void improve(boolean keep) {
        // Every change saves something, so this ends. The limit is for rounding.
        for (int i = 0; i < 1000; i++) {
            for (int p = 1; p <= last; p++) {
                forth[p] = forth[p - 1] + cost(at[p - 1], at[p]);
                back[p] = back[p - 1] + (p == 1 ? 0 : cost(at[p], at[p - 1]));
            }
            if (!change(keep ? 2 : 1)) return;
        }
    }

    /** Swaps two neighbouring parts and improves again, and keeps what got shorter. */
    private void shake() {
        if (last < 5) return;
        var random = new Random(last);
        double least = forth[last];
        for (int i = 0; i < SHAKES; i++) {
            int[] best = at.clone();
            int a = 1 + random.nextInt(last - 2);
            int b = a + 1 + random.nextInt(Math.min(PART, last - a - 1)), c = b + 1 + random.nextInt(Math.min(PART, last - b));
            System.arraycopy(best, b, at, a, c - b);
            System.arraycopy(best, a, at, a + c - b, b - a);
            improve(false);
            if (forth[last] < least - 0.01) least = forth[last];
            else System.arraycopy(best, 0, at, 0, at.length);
        }
    }

    /** The one change that saves most: a part turned round, or up to three places moved elsewhere. */
    private boolean change(int first) {
        double best = -0.01;
        int from = 0, to = 0, behind = 0;
        for (int i = first; i <= last; i++) {
            for (int j = i; j <= last; j++) {
                double cut = cost(at[i - 1], at[i]) + next(at[j], j + 1);
                if (j > i) {
                    double saved = cost(at[i - 1], at[j]) + back[j] - back[i] + next(at[i], j + 1) - cut - forth[j] + forth[i];
                    if (saved < best) {
                        best = saved;
                        from = i;
                        to = j;
                        behind = -1;
                    }
                }
                if (j - i >= MOVED) continue;
                double closed = next(at[i - 1], j + 1) - cut;
                for (int k = first - 1; k <= last; k++) {
                    if (k >= i - 1 && k <= j) continue;
                    double saved = closed + cost(at[k], at[i]) + next(at[j], k + 1) - next(at[k], k + 1);
                    if (saved < best) {
                        best = saved;
                        from = i;
                        to = j;
                        behind = k;
                    }
                }
            }
        }
        if (from == 0) return false;
        int[] part = Arrays.copyOfRange(at, from, to + 1);
        if (behind < 0) {
            for (int i = 0; i < part.length; i++) at[to - i] = part[i];
        } else if (behind < from) {
            System.arraycopy(at, behind + 1, at, behind + 1 + part.length, from - behind - 1);
            System.arraycopy(part, 0, at, behind + 1, part.length);
        } else {
            System.arraycopy(at, to + 1, at, from, behind - to);
            System.arraycopy(part, 0, at, behind + 1 - part.length, part.length);
        }
        return true;
    }
}
