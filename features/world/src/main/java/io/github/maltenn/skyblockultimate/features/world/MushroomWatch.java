package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.function.BiConsumer;

/** Packet lifetime and first sight are independent of whether the last scan saw the block. */
final class MushroomWatch {
    private static final class Candidate {
        final Vec3 corner;
        long last;
        boolean found;
        double distance;

        Candidate(Vec3 corner) { this.corner = corner; }
    }

    private final LinkedHashMap<Vec3, Candidate> recent = new LinkedHashMap<>();
    private final ArrayList<Candidate> ranked = new ArrayList<>(64);
    private static final Comparator<Candidate> ORDER = Comparator.comparingDouble(c -> c.distance);

    void packet(Vec3 p, Vec3 feet, long range, long now) {
        double x = Math.floor(p.x()), z = Math.floor(p.z());
        if (p.x() < x + .45 || p.x() > x + .55 || p.z() < z + .45 || p.z() > z + .55
                || !(p.distanceTo(feet) <= range)) return;
        Vec3 corner = new Vec3(x, Math.floor(p.y()), z);
        Candidate c = recent.get(corner);
        if (c == null || now - c.last >= 3000) c = new Candidate(corner);
        c.last = now;
        recent.putLast(corner, c);
        if (recent.size() > 64) recent.pollFirstEntry();
    }

    void clear() { recent.clear(); }

    void remove(Vec3 corner) { recent.remove(corner); }

    void scan(long now, Vec3 feet, long range, VisibleBlocks blocks,
              BiConsumer<Vec3, Boolean> visible) {
        if (recent.isEmpty()) return;
        var it = recent.values().iterator();
        while (it.hasNext()) {
            Candidate c = it.next();
            if (now - c.last >= 3000) it.remove();
            else {
                c.distance = c.corner.add(.5, 0, .5).distanceTo(feet);
                if (c.distance <= range) ranked.add(c);
            }
        }
        ranked.sort(ORDER);
        for (int i = 0; i < Math.min(24, ranked.size()); i++) {
            Candidate c = ranked.get(i);
            var cube = blocks.cube(c.corner, 0, 0).orElse(null);
            if (cube == null) continue;
            for (var block : cube.visible()) {
                if (c.corner.equals(block.position()) && MushroomSignals.BLOCKS.contains(block.block())) {
                    boolean first = !c.found;
                    c.found = true;
                    visible.accept(c.corner, first);
                    break;
                }
            }
        }
        ranked.clear();
    }
}
