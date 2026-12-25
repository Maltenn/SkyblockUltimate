package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

final class CritterSight {
    static final long FORGET_MS = 30_000;
    /** @param named the game shows its name over it */
    record Sighting(int id, CritterKind kind, Vec3 position, Optional<Box> box, boolean named) {}

    private final Map<Integer, Long> last = new HashMap<>();
    private final Map<Integer, Sighting> visible = new LinkedHashMap<>();

    List<Sighting> update(List<Sighting> current, long now) {
        last.values().removeIf(time -> now - time >= FORGET_MS);
        visible.clear();
        var fresh = new ArrayList<Sighting>();
        // Prefer the measured box. Two adjacent real bodies must stay distinct.
        for (var s : current) {
            if (s.box().isPresent()) visible.putIfAbsent(s.id(), s);
        }
        for (var s : current) {
            if (s.box().isEmpty() && visible.values().stream().noneMatch(b -> b.box().isPresent()
                    && b.kind() == s.kind() && b.position().distanceTo(s.position()) <= 1)) {
                visible.putIfAbsent(s.id(), s);
            }
        }
        for (var s : visible.values()) {
            if (last.put(s.id(), now) == null) fresh.add(s);
        }
        return fresh;
    }

    Sighting byId(int id) { return visible.get(id); }

    List<Sighting> visible() { return List.copyOf(visible.values()); }

    Optional<Sighting> nearest(Vec3 feet) {
        return nearest(feet, null);
    }

    Optional<Sighting> nearest(Vec3 feet, CritterKind kind) {
        Sighting best = null;
        double nearest = Double.POSITIVE_INFINITY;
        for (var s : visible.values()) {
            if (kind != null && s.kind() != kind) continue;
            double distance = s.position().distanceTo(feet);
            if (best == null || distance < nearest) {
                best = s;
                nearest = distance;
            }
        }
        return Optional.ofNullable(best);
    }
}
