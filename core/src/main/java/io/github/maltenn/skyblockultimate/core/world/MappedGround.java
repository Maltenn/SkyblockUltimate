package io.github.maltenn.skyblockultimate.core.world;

import java.util.Arrays;
import java.util.BitSet;

/**
 * {@link MappedWays} for one visit: which steps turned out to be closed, and where the player's own ground meets them.
 * Holds nothing that is saved.
 */
final class MappedGround {
    /** Blocks between a walked place and a mapped step that are the same ground. */
    private static final double SAME = 1.5, HEIGHT = 1.25;
    /** Changing between the two costs a little, so that a way does not weave. */
    private static final double SWITCH = 2;
    /** Mapped ground counts as this much longer: where both are about as long, the player's own wins. More made old detours win. */
    static final double WEIGHT = 1.05;

    final MappedWays ways;
    /** By step. Kept by the owner for the whole session. */
    private final BitSet closed;
    private final MappedWays.Near near = new MappedWays.Near();
    /** Joins: a walked place, the mapped place at the far end of the step beside it, and that step out and back (or -1). */
    private int[] own = new int[64], far = new int[64], out = new int[64], in = new int[64];
    private double[] cost = new double[64];
    private int joins;
    private int[] ofOwn = new int[0];
    private final int[] ofMapped;
    private int[] nextOwn = new int[64], nextMapped = new int[64];
    /** Walked places looked at so far, and the numbering they had. */
    private int joined, trims;

    MappedGround(MappedWays ways, BitSet closed) {
        this.ways = ways;
        this.closed = closed;
        ofMapped = new int[ways.size()];
        Arrays.fill(ofMapped, -1);
    }

    private MappedGround(MappedGround of) {
        ways = of.ways;
        closed = (BitSet) of.closed.clone();
        own = Arrays.copyOf(of.own, of.joins);
        far = Arrays.copyOf(of.far, of.joins);
        out = Arrays.copyOf(of.out, of.joins);
        in = Arrays.copyOf(of.in, of.joins);
        cost = Arrays.copyOf(of.cost, of.joins);
        nextOwn = Arrays.copyOf(of.nextOwn, of.joins);
        nextMapped = Arrays.copyOf(of.nextMapped, of.joins);
        joins = of.joins;
        ofOwn = of.ofOwn.clone();
        ofMapped = of.ofMapped.clone();
        joined = of.joined;
        trims = of.trims;
    }

    /** For searching ways on another thread, once everything is joined. It is never changed. */
    MappedGround copy() { return new MappedGround(this); }

    /** The same steps, closed as they are now and without joins, for another thread. */
    MappedGround bare() { return new MappedGround(ways, (BitSet) closed.clone()); }

    /** Off the client thread, for the places known when the island was entered. */
    void join(double[][] places, int trims) {
        this.trims = trims;
        for (int n = 0; n < places[0].length; n++) join(n, places[0][n], places[1][n], places[2][n]);
    }

    /** Places learned since the last time. */
    void join(WalkGraph graph) {
        if (trims != graph.trims()) {
            if (graph.trims() == trims + 1) renumber(graph.moved());
            else {
                joins = joined = 0;
                Arrays.fill(ofOwn, -1);
                Arrays.fill(ofMapped, -1);
            }
            trims = graph.trims();
        }
        while (joined < graph.size()) join(joined, graph.x(joined), graph.y(joined), graph.z(joined));
    }

    private void join(int place, double x, double y, double z) {
        joined = place + 1;
        if (ofOwn.length <= place) {
            int before = ofOwn.length;
            ofOwn = Arrays.copyOf(ofOwn, Math.max(256, place * 2));
            Arrays.fill(ofOwn, before, ofOwn.length, -1);
        }
        ways.near(x, y, z, SAME, HEIGHT, near);
        for (int i = 0; i < near.count; i++) {
            int step = near.step[i], twin = ways.twin(step);
            double length = ways.cost(step) * WEIGHT, t = near.along[i], aside = near.beside[i] + SWITCH;
            add(place, ways.to(step), step, twin, aside + length * (1 - t));
            add(place, ways.from(step), twin, step, aside + length * t);
        }
    }

    private void add(int place, int end, int stepOut, int stepIn, double price) {
        if (joins == own.length) {
            int more = joins * 2;
            own = Arrays.copyOf(own, more);
            far = Arrays.copyOf(far, more);
            out = Arrays.copyOf(out, more);
            in = Arrays.copyOf(in, more);
            cost = Arrays.copyOf(cost, more);
            nextOwn = Arrays.copyOf(nextOwn, more);
            nextMapped = Arrays.copyOf(nextMapped, more);
        }
        own[joins] = place;
        far[joins] = end;
        out[joins] = stepOut;
        in[joins] = stepIn;
        cost[joins] = price;
        link(joins++);
    }

    private void link(int join) {
        nextOwn[join] = ofOwn[own[join]];
        ofOwn[own[join]] = join;
        nextMapped[join] = ofMapped[far[join]];
        ofMapped[far[join]] = join;
    }

    /** The oldest places were dropped and the rest moved up, in the same order. */
    private void renumber(int[] moved) {
        Arrays.fill(ofOwn, -1);
        Arrays.fill(ofMapped, -1);
        int kept = 0;
        for (int j = 0; j < joins; j++) {
            if (moved[own[j]] < 0) continue;
            own[kept] = moved[own[j]];
            far[kept] = far[j];
            out[kept] = out[j];
            in[kept] = in[j];
            cost[kept] = cost[j];
            link(kept++);
        }
        joins = kept;
        int places = 0;
        for (int n = 0; n < Math.min(joined, moved.length); n++) if (moved[n] >= 0) places++;
        joined = places;
    }

    int firstOfOwn(int place) { return ofOwn[place]; }
    int firstOfMapped(int place) { return ofMapped[place]; }
    int nextOfOwn(int join) { return nextOwn[join]; }
    int nextOfMapped(int join) { return nextMapped[join]; }
    int own(int join) { return own[join]; }
    int far(int join) { return far[join]; }
    double cost(int join) { return cost[join]; }
    boolean leadsOut(int join) { return open(out[join]); }
    boolean leadsIn(int join) { return open(in[join]); }

    boolean open(int step) { return step >= 0 && !closed.get(step); }

    /** A wall stands there now: closed both ways until the game ends. */
    void close(int step) {
        closed.set(step);
        if (ways.twin(step) >= 0) closed.set(ways.twin(step));
    }

    /** Only this change from one ground to the other. */
    void cut(int join) { out[join] = in[join] = -1; }
}
