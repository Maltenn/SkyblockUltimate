package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;
class DnaSolverTest {
    private final DnaSolver solver = new DnaSolver();
    private static final String BASE = "ce9a";
    private static final String FLIP = "ae9c";

    @Test void simpleAndCached() {
        assertEquals(0, solver.solve(new DnaBoard(BASE.repeat(9)), "auto").orElseThrow().swapsLeft());
        var key = BASE + FLIP + BASE.repeat(7);
        var plan = solver.solve(new DnaBoard(key), "auto").orElseThrow();
        assertEquals(List.of(new DnaPlan.Swap(10, 37)), plan.swaps());
        assertSame(plan, solver.solve(new DnaBoard(key), "auto").orElseThrow());
    }

    @Test void impossibleWithFrozenNeighbors() {
        // A jump of three rows cannot fit into the two edges surrounding column 1.
        var board = new DnaBoard(BASE.repeat(2) + FLIP.repeat(7));
        assertTrue(solver.solve(board, "fixed", 1, 1).isEmpty());
        apply(board, solver.solve(board, "auto", 1, 1).orElseThrow());
    }

    private static boolean connects(String a, String b) {
        for (char c : BASE.toCharArray()) if (Math.abs(a.indexOf(c) - b.indexOf(c)) > 1) return false;
        return true;
    }

    private static void apply(DnaBoard board, DnaPlan plan) {
        char[] key = board.key().toCharArray();
        for (var swap : plan.swaps()) {
            assertEquals(swap.first() % 9, swap.second() % 9);
            int x = swap.first() % 9 * 4 + swap.first() / 9 - 1;
            int y = swap.second() % 9 * 4 + swap.second() / 9 - 1;
            char tmp = key[x];
            key[x] = key[y];
            key[y] = tmp;
        }
        var result = new DnaBoard(new String(key));
        for (int i = 1; i < 9; i++) assertTrue(connects(result.column(i - 1), result.column(i)));
    }

    // Breadth-first enumeration by all six possible exchanges, independent of cycle costs.
    private static Map<String, Integer> distances(String start) {
        var costs = new HashMap<String, Integer>();
        var queue = new ArrayDeque<String>();
        queue.add(start);
        costs.put(start, 0);
        while (!queue.isEmpty()) {
            String s = queue.remove();
            for (int i = 0; i < 4; i++) for (int j = i + 1; j < 4; j++) {
                char[] a = s.toCharArray();
                a[i] = s.charAt(j);
                a[j] = s.charAt(i);
                String t = new String(a);
                if (costs.putIfAbsent(t, costs.get(s) + 1) == null) queue.add(t);
            }
        }
        assertEquals(24, costs.size());
        return costs;
    }

    @Test void exhaustiveWindowsAndFullBoards() {
        var random = new Random(721);
        var orders = distances(BASE).keySet().stream().sorted().toList();
        for (int test = 0; test < 200; test++) {
            var all = new StringBuilder();
            for (int i = 0; i < 9; i++) all.append(orders.get(random.nextInt(24)));
            var full = new DnaBoard(all.toString());
            apply(full, solver.solve(full, "fixed").orElseThrow());
            int span = 1 + test % 2;
            String left = full.column(0);
            String right = span == 1 ? left : full.column(8);
            var board = new DnaBoard(left + all.substring(4, 4 + span * 4) + right.repeat(8 - span));
            var second = span == 1 ? Map.of(right, 0) : distances(board.column(2));
            int min = Integer.MAX_VALUE;
            for (var a : distances(board.column(1)).entrySet()) for (var b : second.entrySet()) {
                if (connects(left, a.getKey()) && connects(a.getKey(), b.getKey()) && connects(b.getKey(), right))
                    min = Math.min(min, a.getValue() + b.getValue());
            }
            var result = solver.solve(board, "fixed", 1, span);
            assertEquals(min, result.map(DnaPlan::swapsLeft).orElse(Integer.MAX_VALUE));
            result.ifPresent(p -> apply(board, p));
        }
    }
}
