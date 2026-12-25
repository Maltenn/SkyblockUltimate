package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.*;

/** Breadth first by number of timed moves. Sibling branches share a frozen
 * event snapshot and resume in one scratch simulator. */
final class WaterPlanner {
    static final int BUDGET = 512;
    /** What a lever before the water costs, so a slightly later end can still be the quicker room. */
    private static final int PULL = 10;
    record Move(int type, int tick) {}
    record Plan(List<Move> moves, int finish) {}
    private record Branch(int mask, Branch parent, int type, int tick, int depth, WaterSim before) {}

    private final ArrayDeque<Branch> queue = new ArrayDeque<>();
    private final WaterSim initial, sim;
    private final int target;
    private final int[] lead;
    private int nodes, steps, bestCost = Integer.MAX_VALUE;
    private Branch current;
    private Plan best;

    WaterPlanner(WaterBoard board, int elapsed) {
        this(board, elapsed, new int[6]);
    }

    /** The lead is how long the player needs to reach each lever while the water runs. */
    WaterPlanner(WaterBoard board, int elapsed, int[] lead) {
        this.lead = lead;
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
        if (parent.depth >= 5) return;
        if (choices == 0 || queue.size() + nodes >= BUDGET) return;
        var snapshot = state.snapshot();
        while (choices != 0 && queue.size() + nodes < BUDGET) {
            int type = Integer.numberOfTrailingZeros(choices);
            choices &= choices - 1;
            boolean first = parent.depth == 0 && initial.source;
            int reached = first ? initial.tick + lead[type]
                    : parent.tick + WaterFrame.walk(parent.depth == 0 ? WaterFrame.SOURCE : parent.type, type);
            // Waiting in the middle of the flow would only repeat what a later moment offers.
            if (reached > tick && !first && !state.settled()) continue;
            queue.add(new Branch(parent.mask, parent, type, Math.max(tick, reached), parent.depth + 1, snapshot));
        }
    }

    private void begin() {
        current = queue.removeFirst();
        nodes++;
        sim.copyFrom(current.before);
        if (current.parent != null) {
            steps += Math.max(0, current.tick - sim.tick);
            sim.run(current.tick);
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
        int cost = sim.lastToggle + PULL * Integer.bitCount(current.mask);
        if (cost < bestCost || cost == bestCost && moves.size() < best.moves.size()) {
            bestCost = cost;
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
                    || best != null && sim.closed != 0
                    && sim.tick + PULL * Integer.bitCount(current.mask) >= bestCost) {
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
