package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.*;

/** Breadth first by number of timed moves. Sibling branches share a frozen
 * event snapshot and resume in one scratch simulator. */
final class WaterPlanner {
    static final int BUDGET = 512;
    record Move(int type, int tick) {}
    record Plan(List<Move> moves, int finish) {}
    private record Branch(int mask, Branch parent, int type, int tick, int depth, WaterSim before) {}

    private final ArrayDeque<Branch> queue = new ArrayDeque<>();
    private final WaterSim initial, sim;
    private final int target;
    private int nodes, steps;
    private Branch current;
    private Plan best;

    WaterPlanner(WaterBoard board, int elapsed) {
        initial = new WaterSim(board, elapsed);
        sim = new WaterSim(board, elapsed);
        target = board.closed | initial.outlets;
        if (initial.source) {
            queue.add(new Branch(0, null, -1, elapsed, 0, initial));
            branch(board.types, queue.getFirst(), initial);
        } else {
            for (int mask = 0; mask < 64; mask++) {
                if ((mask & ~board.types) == 0) queue.add(new Branch(mask, null, -1, elapsed, 0, initial));
            }
        }
    }

    private void branch(int choices, Branch parent, WaterSim state) {
        int tick = state.tick;
        if (parent.depth >= 5 || parent.depth > 0 && tick - parent.tick < 4) return;
        if (choices == 0 || queue.size() + nodes >= BUDGET) return;
        var snapshot = state.snapshot();
        while (choices != 0 && queue.size() + nodes < BUDGET) {
            int type = Integer.numberOfTrailingZeros(choices);
            queue.add(new Branch(parent.mask, parent, type, tick, parent.depth + 1, snapshot));
            choices &= choices - 1;
        }
    }

    private void begin() {
        current = queue.removeFirst();
        nodes++;
        sim.copyFrom(current.before);
        if (current.parent != null) {
            sim.flip(current.type);
        } else {
            for (int i = 0; i < 6; i++) if ((current.mask & (1 << i)) != 0) sim.flip(i);
            if (!initial.source) sim.startWater();
        }
    }

    private void consider() {
        if (sim.closed != 0 || sim.outlets != target || sim.lastToggle == 0) return;
        var moves = new ArrayList<Move>();
        for (int i = 0; i < 6; i++) if ((current.mask & (1 << i)) != 0) moves.add(new Move(i, 0));
        if (!initial.source) moves.add(new Move(WaterFrame.SOURCE, 0));
        int prefix = moves.size();
        for (Branch b = current; b.parent != null; b = b.parent) moves.add(prefix, new Move(b.type, b.tick));
        if (best == null || sim.lastToggle < best.finish
                || sim.lastToggle == best.finish && moves.size() < best.moves.size()) {
            best = new Plan(List.copyOf(moves), sim.lastToggle);
        }
    }

    boolean done() { return current == null && queue.isEmpty(); }
    Plan result() { return best; }
    int nodes() { return nodes; }

    /** Budget counts simulation advances, one step per flow pulse. */
    int slice(int limit) {
        long deadline = System.nanoTime() + 950_000;
        steps = 0;
        while (!done() && steps < limit && System.nanoTime() < deadline) {
            if (current == null) begin();
            sim.pulse();
            steps++;
            if ((sim.closed & ~initial.closed) != 0 || sim.tick - initial.tick > 480
                    || best != null && sim.closed != 0 && sim.tick >= best.finish) {
                current = null;
            } else if (sim.settled()) {
                consider();
                if (sim.closed != 0) branch(sim.board.types, current, sim);
                current = null;
            } else if (sim.decisions != 0 && sim.closed != 0) {
                branch(sim.decisions, current, sim);
            }
        }
        return steps;
    }
}
