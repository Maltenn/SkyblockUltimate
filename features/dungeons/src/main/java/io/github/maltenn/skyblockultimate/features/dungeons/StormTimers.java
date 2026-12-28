package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;

/** Storm's lightning, counted from his greeting, the purple pillar crush, from his first charge line, and his crushes. */
final class StormTimers {
    enum Edge { LIGHTNING, PILLAR }

    /** A crush leaves him open for about ten seconds, so two lines closer than this are about the same one. */
    private static final int ONE_CRUSH = 100;

    /**
     * In Master Mode he charges it in 5 seconds instead of 10 (docs/game/guides/master-mode.md), and the one count from
     * his greeting (Odin, 520 ticks) names no floor. If it is the F7 time, M7 strikes this much sooner; if it is the M7
     * time, F7 strikes this much later. So each floor says "any moment" over its own half of that doubt.
     */
    static final long FLOOR_DOUBT = 100;

    private long lightningAfter = 520, pillarAfter = 55;
    private boolean master;
    private double ticks, charged;
    private boolean lightningDone, pillarDone;
    private int crushes;
    private double crushed;

    void configure(long lightningTicks, long pillarTicks) {
        lightningAfter = lightningTicks;
        pillarAfter = pillarTicks;
    }

    void start(boolean master) {
        this.master = master;
        ticks = 0;
        charged = -1;
        crushes = 0;
        lightningDone = pillarDone = false;
    }

    /** Only the first charge line leads to the purple pillar. */
    void charge(double elapsed) {
        if (charged < 0) charged = elapsed;
    }

    /** Whether this is a new crush. */
    boolean crush(double elapsed) {
        if (crushes > 0 && elapsed - crushed < ONE_CRUSH) return false;
        crushed = elapsed;
        crushes++;
        return true;
    }

    int crushes() { return crushes; }

    /** Three of the four pillars work and each crushes him once, so after two at most one is left. */
    boolean last() { return crushes == 2; }

    /** A corrected clock may rewind the ticks, but never repeats an edge. */
    List<Edge> update(double elapsed) {
        ticks = elapsed;
        boolean lightning = !lightningDone && ticks >= earliest();
        boolean pillar = !pillarDone && charged >= 0 && ticks - charged >= pillarAfter;
        if (!lightning && !pillar) return List.of();
        var edges = new ArrayList<Edge>(2);
        if (lightning) edges.add(Edge.LIGHTNING);
        if (pillar) edges.add(Edge.PILLAR);
        lightningDone |= lightning;
        pillarDone |= pillar;
        return edges;
    }

    private long earliest() { return master ? Math.max(0, lightningAfter - FLOOR_DOUBT) : lightningAfter; }

    private long latest() { return master ? lightningAfter : lightningAfter + FLOOR_DOUBT; }

    /** Ticks until it can strike, zero while it may at any moment, empty once it struck. */
    OptionalLong lightning() {
        return lightningDone && ticks >= latest() ? OptionalLong.empty() : left(earliest() - ticks);
    }

    /** Ticks left, empty before the charge line and after the crush. */
    OptionalLong pillar() {
        return charged < 0 || pillarDone ? OptionalLong.empty() : left(pillarAfter - (ticks - charged));
    }

    private static OptionalLong left(double ticks) {
        return OptionalLong.of(Math.max(0, (long) Math.ceil(ticks)));
    }
}
