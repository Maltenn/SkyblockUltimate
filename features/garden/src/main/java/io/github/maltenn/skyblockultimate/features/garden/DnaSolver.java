package io.github.maltenn.skyblockultimate.features.garden;

import java.util.*;

final class DnaSolver {
    private static final List<String> ORDERS = orders();
    private static final int N = ORDERS.size();
    private static final int[][] NEIGHBORS = neighbors();
    private static final int INF = 100;
    private DnaBoard last;
    private String rule;
    private Optional<DnaPlan> cached;
    private boolean free;

    Optional<DnaPlan> solve(DnaBoard board, String ends) {
        return solve(board, ends, 1, 7);
    }

    // Restricted movable span for exhaustive checks.
    Optional<DnaPlan> solve(DnaBoard board, String ends, int first, int lastColumn) {
        boolean standard = first == 1 && lastColumn == 7;
        if (standard && board.equals(last) && ends.equals(rule)) return cached;
        boolean auto = ends.equals("auto");
        var plan = ends.equals("free") || (auto && free)
                ? search(board, 0, 8) : search(board, first, lastColumn);
        if (auto && plan.isEmpty()) {
            plan = search(board, 0, 8);
            free = plan.isPresent();
        }
        if (standard) {
            last = board;
            rule = ends;
            cached = plan;
        }
        return plan;
    }

    private static List<String> orders() {
        var orders = new ArrayList<String>();
        for (char a : DnaBoard.COLORS.toCharArray()) {
            for (char b : DnaBoard.COLORS.toCharArray()) {
                if (a == b) continue;
                String rest = DnaBoard.COLORS.replace("" + a, "").replace("" + b, "");
                orders.add("" + a + b + rest);
                orders.add("" + a + b + rest.charAt(1) + rest.charAt(0));
            }
        }
        return List.copyOf(orders);
    }

    private static int[][] neighbors() {
        int[][] result = new int[N][];
        for (int i = 0; i < N; i++) {
            String left = ORDERS.get(i);
            result[i] = java.util.stream.IntStream.range(0, N).filter(j -> {
                for (int row = 0; row < 4; row++) {
                    if (Math.abs(ORDERS.get(j).indexOf(left.charAt(row)) - row) > 1) return false;
                }
                return true;
            }).toArray();
        }
        return result;
    }

    private static Optional<DnaPlan> search(DnaBoard board, int first, int last) {
        int[][] parent = new int[9][N];
        int[] costs = new int[N];
        for (int col = 0; col < 9; col++) {
            String source = board.column(col);
            int[] next = new int[N];
            Arrays.fill(next, INF);
            for (int order = 0; order < N; order++) {
                String target = ORDERS.get(order);
                if ((col < first || col > last) && !source.equals(target)) continue;
                int cost = transform(source, target, col, null);
                for (int prev : NEIGHBORS[order]) {
                    if (costs[prev] + cost < next[order]) {
                        next[order] = costs[prev] + cost;
                        parent[col][order] = prev;
                    }
                }
            }
            costs = next;
        }
        int best = 0;
        for (int i = 1; i < N; i++) if (costs[i] < costs[best]) best = i;
        if (costs[best] == INF) return Optional.empty();
        int[] path = new int[9];
        for (int col = 8; col >= 0; col--) {
            path[col] = best;
            best = parent[col][best];
        }
        var swaps = new ArrayList<DnaPlan.Swap>();
        for (int col = 0; col < 9; col++) transform(board.column(col), ORDERS.get(path[col]), col, swaps);
        return Optional.of(new DnaPlan(swaps));
    }

    // Fixing the first misplaced row splits off one element of its permutation cycle.
    private static int transform(String source, String target, int col, List<DnaPlan.Swap> output) {
        char[] cells = source.toCharArray();
        int count = 0;
        for (int i = 0; i < 3; i++) {
            if (cells[i] == target.charAt(i)) continue;
            int j = i + 1;
            while (cells[j] != target.charAt(i)) j++;
            cells[j] = cells[i];
            cells[i] = target.charAt(i);
            count++;
            if (output != null) output.add(new DnaPlan.Swap(DnaBoard.slot(col, i), DnaBoard.slot(col, j)));
        }
        return count;
    }
}
