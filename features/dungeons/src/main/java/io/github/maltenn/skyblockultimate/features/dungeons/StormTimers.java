package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;

/** Storm's lightning, counted from his greeting, and the purple pillar crush, from his first charge line. */
final class StormTimers {
    enum Edge { LIGHTNING, PILLAR }

    private long lightningAfter = 520, pillarAfter = 55;
    private double ticks, charged;
    private boolean lightningDone, pillarDone;

    void configure(long lightningTicks, long pillarTicks) {
        lightningAfter = lightningTicks;
        pillarAfter = pillarTicks;
    }

    void start() {
        ticks = 0;
        charged = -1;
        lightningDone = pillarDone = false;
    }

    /** Only the first charge line leads to the purple pillar. */
    void charge(double elapsed) {
        if (charged < 0) charged = elapsed;
    }

    /** A corrected clock may rewind the ticks, but never repeats an edge. */
    List<Edge> update(double elapsed) {
        ticks = elapsed;
        boolean lightning = !lightningDone && ticks >= lightningAfter;
        boolean pillar = !pillarDone && charged >= 0 && ticks - charged >= pillarAfter;
        if (!lightning && !pillar) return List.of();
        var edges = new ArrayList<Edge>(2);
        if (lightning) edges.add(Edge.LIGHTNING);
        if (pillar) edges.add(Edge.PILLAR);
        lightningDone |= lightning;
        pillarDone |= pillar;
        return edges;
    }

    /** Ticks left, empty once it struck. */
    OptionalLong lightning() {
        return lightningDone ? OptionalLong.empty() : left(lightningAfter - ticks);
    }

    /** Ticks left, empty before the charge line and after the crush. */
    OptionalLong pillar() {
        return charged < 0 || pillarDone ? OptionalLong.empty() : left(pillarAfter - (ticks - charged));
    }

    private static OptionalLong left(double ticks) {
        return OptionalLong.of(Math.max(0, (long) Math.ceil(ticks)));
    }
}
