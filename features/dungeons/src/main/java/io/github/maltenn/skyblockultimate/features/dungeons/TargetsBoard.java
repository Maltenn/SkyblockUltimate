package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

final class TargetsBoard extends DeviceBoard {
    private Vec3 player, plate, first, target;
    private boolean on, fixedX, fixedZ;
    private long leftAt, hits;
    private int stray;
    private List<NameTag> tags = List.of();
    private Set<Vec3> previous = Set.of();
    private final Set<Vec3> marks = new LinkedHashSet<>();
    private final DoubleSummaryStatistics xs = new DoubleSummaryStatistics();
    private final DoubleSummaryStatistics ys = new DoubleSummaryStatistics();
    private final DoubleSummaryStatistics zs = new DoubleSummaryStatistics();

    long hits() { return hits; }
    int stray() { return stray; }
    Vec3 target() { return target; }
    Set<Vec3> marks() { return marks; }
    boolean started() { return first != null; }
    boolean visible(long now) { return on && started() && (!finished() || showingDone(now)); }
    boolean expired(long now) { return started() && !finished() && !on && now - leftAt > 1000; }

    void observe(Vec3 feet, Vec3 underfoot, List<NameTag> names, long now) {
        player = feet;
        tags = names;
        if (!started()) plate = underfoot;
        boolean here = plate != null && plate.equals(underfoot);
        if (on && !here) leftAt = now;
        on = here;
        if (started() && !finished() && active(tags, centre())) complete("tag", false, now);
    }

    private Vec3 centre() {
        return new Vec3(mid(xs), mid(ys), mid(zs));
    }

    private static double mid(DoubleSummaryStatistics axis) {
        return (axis.getMin() + axis.getMax() + 1) / 2;
    }

    boolean light(Vec3 p, long now) {
        if (!on || finished() || p.equals(target)) return false;
        if (first == null) {
            if (p.distanceTo(player) > 24) return false;
            first = p;
            begin(now, active(tags, p.add(.5, .5, .5)));
            if (finished()) return false;
        } else {
            boolean sameX = p.x() == first.x(), sameZ = p.z() == first.z();
            if (p.distanceTo(first) > 6 || (!sameX && !sameZ) || fixedX && !sameX || fixedZ && !sameZ) {
                stray++;
                return false;
            }
            // A vertical pair still fits both planes.
            if (!sameX) fixedZ = true;
            if (!sameZ) fixedX = true;
        }
        xs.accept(p.x());
        ys.accept(p.y());
        zs.accept(p.z());
        target = p;
        return true;
    }

    boolean blue(Vec3 p, long now) {
        if (finished() || !p.equals(target) || !on && now - leftAt >= 1000) return false;
        marks.add(p);
        hits++;
        target = null;
        return true;
    }

    void poll(Set<Vec3> emeralds, long now) {
        if (target != null && !emeralds.contains(target)) blue(target, now);
        for (var p : emeralds) if (!previous.contains(p)) light(p, now);
        previous = Set.copyOf(emeralds);
    }

    void chat(boolean own, long now) {
        // A teammate's line cannot identify this board. The local Active transition
        // independently confirms it, including when it follows their line within 2s.
        if (own && started() && !expired(now)) complete("chat", true, now);
    }
}
