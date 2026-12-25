package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.core.data.WayFix;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

/** The places and steps of an island as its file has them, with corrections put in before they are linked. */
record WayFixes(int[][] places, int[] a, int[] b, int[] flags, int[] extra) {
    /** A new way begins at a known place this close, in blocks, and so hangs together with the rest. */
    private static final double SAME = 1.5;

    WayFixes apply(List<WayFix> fixes) {
        int size = places[0].length, count = 0;
        int more = fixes.stream().flatMap(f -> f.added().stream()).mapToInt(l -> l.points().size()).sum();
        int[][] at = new int[3][];
        for (int axis = 0; axis < 3; axis++) at[axis] = Arrays.copyOf(places[axis], size + more);
        int[] from = new int[a.length + more], to = new int[from.length], kind = new int[from.length], cost = new int[from.length];
        for (int i = 0; i < a.length; i++) {
            if (closed(fixes, a[i], b[i])) continue;
            from[count] = a[i];
            to[count] = b[i];
            kind[count] = flags[i];
            cost[count++] = extra[i];
        }
        var made = new HashMap<List<Integer>, Integer>();
        for (var fix : fixes) {
            for (var line : fix.added()) {
                int last = -1;
                for (var point : line.points()) {
                    int here = made.getOrDefault(point, -1);
                    if (here < 0) here = known(point);
                    if (here < 0) {
                        here = size++;
                        for (int axis = 0; axis < 3; axis++) at[axis][here] = point.get(axis);
                        made.put(point, here);
                    }
                    if (last >= 0 && last != here) {
                        from[count] = last;
                        to[count] = here;
                        kind[count++] = switch (line.kind()) {
                            case WALK -> MappedWays.FORTH | MappedWays.BACK;
                            case ONE_WAY -> MappedWays.FORTH;
                            case LEAP -> MappedWays.FORTH | MappedWays.LEAP;
                        };
                    }
                    last = here;
                }
            }
        }
        for (int axis = 0; axis < 3; axis++) at[axis] = Arrays.copyOf(at[axis], size);
        return new WayFixes(at, Arrays.copyOf(from, count), Arrays.copyOf(to, count), Arrays.copyOf(kind, count), Arrays.copyOf(cost, count));
    }

    private boolean closed(List<WayFix> fixes, int from, int to) {
        for (var fix : fixes) {
            for (var box : fix.closed()) {
                if (box.cuts(places[0][from] + 0.5, places[1][from], places[2][from] + 0.5,
                        places[0][to] + 0.5, places[1][to], places[2][to] + 0.5)) return true;
            }
        }
        return false;
    }

    /** The nearest place of the file, or -1. */
    private int known(List<Integer> point) {
        int best = -1;
        double nearest = SAME * SAME;
        for (int n = 0; n < places[0].length; n++) {
            double dx = places[0][n] - point.get(0), dy = places[1][n] - point.get(1), dz = places[2][n] - point.get(2);
            double d = dx * dx + dy * dy + dz * dz;
            if (d <= nearest && (best < 0 || d < nearest)) {
                nearest = d;
                best = n;
            }
        }
        return best;
    }
}
