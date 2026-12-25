package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.*;
import java.util.stream.Collectors;

final class BoulderSolver {
    enum Push {
        FORWARD(-1, 0), BACK(1, 0), LEFT(0, -1), RIGHT(0, 1);

        final int dr;
        final int dc;

        Push(int dr, int dc) {
            this.dr = dr;
            this.dc = dc;
        }
    }

    record Press(int row, int col, Push push) {
        long apply(long mask) {
            int from = row * 7 + col;
            return mask ^ (1L << from) ^ (1L << (from + 7 * push.dr + push.dc));
        }
    }

    enum Status { PLAN, OPEN, NO_ROUTE, LIMIT }
    /** @param known a recorded way for exactly this board, which may push a box into a filled place */
    record Result(Status status, List<Press> presses, List<Integer> path, boolean known) {
        Result(Status status, List<Press> presses, List<Integer> path) {
            this(status, presses, path, false);
        }

        /** The plan after its next press was seen, or null when something else moved. */
        Result follow(BoulderBoard before, BoulderBoard now) {
            if (presses.isEmpty()) return null;
            Press p = presses.getFirst();
            if (!known) return p.apply(before.boxes()) == now.boxes() ? advance() : null;
            // Nobody has recorded what the filled place looks like afterwards, only that the way is free.
            if (now.has(p.row, p.col)) return null;
            var rest = presses.subList(1, presses.size());
            return rest.isEmpty() || !now.has(rest.getFirst().row, rest.getFirst().col) ? solve(now)
                    : new Result(status, rest, path, true);
        }

        Result advance() {
            return new Result(presses.size() == 1 ? Status.OPEN : Status.PLAN,
                    presses.subList(1, presses.size()), path);
        }
    }

    private static final Map<Long, List<Press>> KNOWN = PuzzleData.rows("boulder").stream()
            .collect(Collectors.toUnmodifiableMap(f -> board(f[0]), f -> Arrays.stream(f).skip(1)
                    .map(BoulderSolver::press).toList()));

    private static long board(String cells) {
        long mask = 0;
        for (int i = 0; i < cells.length(); i++) if (cells.charAt(i) == '1') mask |= 1L << i;
        return mask;
    }

    private static Press press(String text) {
        return new Press(text.charAt(0) - '0', text.charAt(1) - '0', switch (text.charAt(2)) {
            case 'f' -> Push.FORWARD;
            case 'b' -> Push.BACK;
            case 'l' -> Push.LEFT;
            default -> Push.RIGHT;
        });
    }

    /** The recorded way when it is shorter than what the plain rules allow. */
    static Result solve(BoulderBoard board) {
        var plain = search(board);
        var known = KNOWN.get(board.boxes());
        return known == null || plain.status == Status.OPEN || !plain.presses.isEmpty()
                && plain.presses.size() <= known.size() ? plain : new Result(Status.PLAN, known, List.of(), true);
    }

    private record Node(long mask, Node parent, Press press) {}
    private static final int LIMIT = 200_000;
    private static final Push[] DIRECTIONS = Push.values();
    private static final long BOARD = (1L << 49) - 1;
    private static final long LEFT = BOARD / 127;
    private static final long RIGHT = LEFT << 6;

    private static long flood(long mask) {
        long free = BOARD & ~mask;
        long area = free & (127L << 42);
        while (true) {
            long neighbours = (area << 7) | (area >>> 7) | ((area & ~LEFT) >>> 1) | ((area & ~RIGHT) << 1);
            long expanded = area | (neighbours & free);
            if (expanded == area) return area;
            area = expanded;
        }
    }

    private static boolean inside(int r, int c) {
        return r >= 0 && r < 7 && c >= 0 && c < 7;
    }

    static Result search(BoulderBoard board) {
        var queue = new ArrayDeque<Node>();
        var seen = new HashSet<Long>();
        queue.add(new Node(board.boxes(), null, null));
        seen.add(board.boxes());
        while (!queue.isEmpty()) {
            var node = queue.remove();
            long area = flood(node.mask);
            if ((area & 127) != 0) return solution(node);
            for (int r = 6; r >= 0; r--) {
                for (int c = 0; c < 7; c++) {
                    if ((node.mask & (1L << (7 * r + c))) == 0) continue;
                    for (Push p : DIRECTIONS) {
                        int front = r + p.dr;
                        int side = c + p.dc;
                        if (!inside(front, side) || (node.mask & (1L << (front * 7 + side))) != 0) continue;
                        int behind = r - p.dr;
                        int button = c - p.dc;
                        if (behind != 7 && (!inside(behind, button)
                                || (area & (1L << (behind * 7 + button))) == 0)) continue;
                        var press = new Press(r, c, p);
                        long next = press.apply(node.mask);
                        // The virtual entry strip fixes the entire reachable component (including
                        // its smallest index) for each mask, so the mask alone is a complete key.
                        if (!seen.add(next)) continue;
                        if (seen.size() > LIMIT) return new Result(Status.LIMIT, List.of(), List.of());
                        queue.add(new Node(next, node, press));
                    }
                }
            }
        }
        return new Result(Status.NO_ROUTE, List.of(), List.of());
    }

    private static Result solution(Node end) {
        var presses = new ArrayList<Press>();
        for (Node n = end; n.parent != null; n = n.parent) presses.add(n.press);
        Collections.reverse(presses);
        // A second flood only on success retains predecessors for the walking line.
        int[] prev = new int[49];
        Arrays.fill(prev, -1);
        var queue = new ArrayDeque<Integer>();
        for (int i = 42; i < 49; i++) {
            if ((end.mask & (1L << i)) == 0) {
                prev[i] = 49;
                queue.add(i);
            }
        }
        int i;
        while ((i = queue.remove()) >= 7) {
            for (Push p : DIRECTIONS) {
                int r = i / 7 + p.dr;
                int c = i % 7 + p.dc;
                int j = 7 * r + c;
                if (inside(r, c) && prev[j] == -1 && (end.mask & (1L << j)) == 0) {
                    prev[j] = i;
                    queue.add(j);
                }
            }
        }
        var path = new ArrayList<Integer>();
        for (; i != 49; i = prev[i]) path.add(i);
        Collections.reverse(path);
        return new Result(presses.isEmpty() ? Status.OPEN : Status.PLAN, List.copyOf(presses), List.copyOf(path));
    }
}
