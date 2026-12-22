package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import java.util.function.Function;

final class LightsBoard extends DeviceBoard {
    private Set<Vec3> group = Set.of();
    private List<Vec3> left = List.of();
    private long allOn = -1;
    private boolean known;

    List<Vec3> left() { return left; }
    boolean visible(long now) { return known && (!finished() || showingDone(now)); }

    void read(Vec3 eyes, List<Vec3> levers, List<NameTag> tags,
              Function<Vec3, Optional<Boolean>> power, long now) {
        if (finished() && !showingDone(now)) return;
        if (levers.size() < 4) {
            group = Set.of();
            left = List.of();
            allOn = -1;
            known = false;
            return;
        }
        var next = nearest(eyes, levers, tags);
        boolean changed = !group.equals(next);
        group = next;
        known = false;
        var off = new ArrayList<Vec3>();
        for (var p : group) {
            var state = power.apply(p);
            if (state.isEmpty()) continue;
            known = true;
            if (!state.get()) off.add(p);
        }
        left = List.copyOf(off);
        if (changed || !known || !left.isEmpty()) allOn = -1;
        if (group.isEmpty() || finished()) return;
        double x = 0, y = 0, z = 0;
        for (var p : group) {
            x += p.x();
            y += p.y();
            z += p.z();
        }
        int n = group.size();
        boolean active = active(tags, new Vec3(x/n + .5, y/n + .5, z/n + .5));
        if (changed || !known) begin(now, active);
        else if (active) complete("tag", false, now);
        if (known && left.isEmpty() && allOn < 0) allOn = now;
        tick(now);
    }

    void tick(long now) {
        if (allOn >= 0 && now - allOn >= 1000) complete("levers", false, now);
    }

    void chat(long now) {
        if (known) complete("chat", true, now);
    }

    // Try anchors nearest first, preferring the largest group at the same anchor.
    static Set<Vec3> nearest(Vec3 eyes, List<Vec3> levers, List<NameTag> tags) {
        if (levers.size() < 4) return Set.of();
        var candidates = new ArrayList<Vec3>();
        for (var p : levers) {
            if (p.distanceTo(eyes) > 15) continue;
            boolean section = false;
            for (var tag : tags) {
                if (tag.position().distanceTo(p) <= 2 && GoldorPatterns.LEVER.compiled().matcher(tag.text()).matches()) {
                    section = true;
                    break;
                }
            }
            if (!section) candidates.add(p);
        }
        candidates.sort(Comparator.comparingDouble(eyes::distanceTo));
        for (var anchor : candidates) {
            if (anchor.distanceTo(eyes) > 8) break;
            Set<Vec3> best = Set.of();
            for (int axis = 0; axis < 2; axis++) {
                boolean alongX = axis == 0;
                var plane = new ArrayList<Vec3>();
                for (var p : candidates) {
                    if (side(p, !alongX) == side(anchor, !alongX)
                            && Math.abs(side(p, alongX) - side(anchor, alongX)) <= 5
                            && Math.abs(p.y() - anchor.y()) <= 4) plane.add(p);
                }
                if (plane.size() < 4) continue;
                // Block corners are integers. Only 6 x 5 windows can contain this
                // anchor. Count before allocating, even in a crowded lever wall.
                for (int dx = 0; dx <= 5 && best.size() < plane.size(); dx++) {
                    double low = side(anchor, alongX) - dx;
                    for (int dy = 0; dy <= 4; dy++) {
                        double bottom = anchor.y() - dy;
                        int count = 0;
                        for (var p : plane) if (inside(p, alongX, low, bottom)) count++;
                        if (count < 4 || count <= best.size()) continue;
                        best = new LinkedHashSet<>();
                        for (var p : plane) if (inside(p, alongX, low, bottom)) best.add(p);
                        if (count == plane.size()) break;
                    }
                }
            }
            if (best.size() >= 4) return best;
        }
        return Set.of();
    }

    private static boolean inside(Vec3 p, boolean alongX, double low, double bottom) {
        double s = side(p, alongX);
        return s >= low && s <= low + 5 && p.y() >= bottom && p.y() <= bottom + 4;
    }

    private static double side(Vec3 p, boolean alongX) { return alongX ? p.x() : p.z(); }
}
