package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

/** Local prediction. Only one circle can be pending, but it can overlap an earlier freeze. */
final class FreezeClock {
    private Vec3 centre;
    private long impact, ready;
    private final Set<Integer> inside = new HashSet<>();
    private final Map<Integer, Long> until = new HashMap<>();
    private final Set<Integer> notified = new HashSet<>();

    void cast(Vec3 feet, long now) {
        if (now < ready) return;
        centre = feet;
        impact = now + 5000;
        ready = now + 10000;
        inside.clear();
    }

    void update(Collection<FightBook.Fight> fights, Set<String> skip, long now) {
        inside.clear();
        for (var f : fights) {
            if (f.rare == null || skip.contains(f.kind()) || f.phase == FightBook.Phase.DEAD) {
                forget(f.id);
                continue;
            }
            if (centre == null || !f.visible) continue;
            Vec3 p = f.position;
            if (Math.abs(p.y() - centre.y()) <= 5 && Math.hypot(p.x() - centre.x(), p.z() - centre.z()) <= 5)
                inside.add(f.id);
        }
        if (centre != null && now >= impact) {
            for (int id : inside) {
                until.put(id, impact + 10000);
                notified.remove(id);
            }
            centre = null;
            inside.clear();
        }
        until.values().removeIf(end -> end <= now);
        notified.retainAll(until.keySet());
    }

    void forget(int id) {
        inside.remove(id);
        until.remove(id);
        notified.remove(id);
    }

    long remaining(int id, long now) { return Math.max(0, until.getOrDefault(id, now) - now); }

    String label(int id, long now) {
        long left = remaining(id, now);
        if (left > 0) return "Frozen " + seconds(left);
        return inside.contains(id) && now < impact ? "Freeze in " + seconds(impact - now) : "";
    }

    private static String seconds(long millis) {
        long tenths = (millis + 99) / 100;
        return tenths / 10 + "." + tenths % 10 + "s";
    }

    List<Integer> ending(long now) {
        var result = new ArrayList<Integer>();
        until.forEach((id, end) -> {
            if (now < end && end - now <= 5000 && notified.add(id)) result.add(id);
        });
        return result;
    }

    boolean busy() { return centre != null || !until.isEmpty(); }

    void reset() {
        ready = 0;
        centre = null;
        inside.clear();
        until.clear();
        notified.clear();
    }
}
