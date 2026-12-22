package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

final class TenacityGuide {
    private final Deque<ParticleSeen> samples = new ArrayDeque<>();
    private final LinkedHashMap<Vec3, Long> marks = new LinkedHashMap<>();

    void accept(ParticleSeen flame) {
        if (!flame.type().equals(DojoTest.FLAME)) return;
        if (samples.size() == 64) samples.removeFirst();
        samples.addLast(flame);
    }

    List<Shape> shapes(long now, double platform) {
        samples.removeIf(p -> now - p.atMillis() > 250);
        marks.values().removeIf(until -> now >= until);
        var used = new HashSet<ParticleSeen>();
        for (var last : samples.reversed()) {
            if (!used.add(last)) continue;
            var trail = new ArrayList<Vec3>();
            Vec3 previous = last.position();
            trail.add(previous);
            for (var sample : samples.reversed()) {
                if (used.contains(sample) || previous.distanceTo(sample.position()) > 1.5) continue;
                used.add(sample);
                previous = sample.position();
                trail.add(previous);
            }
            Vec3 hit = intersection(trail, platform);
            if (hit == null) continue;
            var square = new Vec3(Math.floor(hit.x()), platform, Math.floor(hit.z()));
            marks.put(square, last.atMillis() + 2000);
            if (marks.size() > 24) marks.pollFirstEntry();
        }
        var out = new ArrayList<Shape>();
        for (var pos : marks.keySet()) out.add(new Shape.Outline(new Box(pos, pos.add(1, .04, 1)),
                0xffff4141, false, false));
        return out;
    }

    // Least squares x(y), z(y) over a descending trail, newest observation first.
    static Vec3 intersection(List<Vec3> trail, double y) {
        var tip = trail.getFirst();
        int n = trail.size();
        if (tip.y() < y || tip.y() >= trail.getLast().y()) return null;
        double x = 0, h = 0, z = 0;
        for (var p : trail) {
            x += p.x() / n;
            h += p.y() / n;
            z += p.z() / n;
        }
        double xx = 0, zz = 0, hh = 0;
        for (var p : trail) {
            xx += (p.x() - x) * (p.y() - h);
            zz += (p.z() - z) * (p.y() - h);
            hh += (p.y() - h) * (p.y() - h);
        }
        if (hh < 1e-6) return null;
        var hit = new Vec3(x + xx * (y - h) / hh, y, z + zz * (y - h) / hh);
        return tip.distanceTo(hit) <= 20 ? hit : null;
    }
}
