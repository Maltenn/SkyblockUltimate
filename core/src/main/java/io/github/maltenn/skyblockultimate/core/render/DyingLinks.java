package io.github.maltenn.skyblockultimate.core.render;

import java.util.HashMap;
import java.util.Map;

/** Short-lived positions of bodies skipped by the renderer, confined to the client thread. */
public final class DyingLinks {
    private static final class Death {
        double x;
        double y;
        double z;
        long tick;
    }

    // Only the lookup key changes. Stored keys are never mutated. This avoids boxing
    // up to four large entity ids per visible label on every frame during a fight.
    private static final class Key {
        int id;

        Key(int id) {
            this.id = id;
        }

        @Override
        public int hashCode() {
            return id;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && id == key.id;
        }
    }

    private final Key lookup = new Key(0);
    private final Map<Key, Death> deaths = new HashMap<>();

    private Death find(int id) {
        lookup.id = id;
        return deaths.get(lookup);
    }

    /** True only for the first hidden frame of a death. */
    public boolean dying(int id, double x, double y, double z, long tick) {
        Death death = find(id);
        boolean first = death == null;
        if (first) {
            death = new Death();
            deaths.put(new Key(id), death);
        }
        death.x = x;
        death.y = y;
        death.z = z;
        death.tick = tick;
        return first;
    }

    public boolean labels(int standId, double x, double y, double z) {
        for (int gap = 1; gap <= 4; gap++) {
            Death death = find(standId - gap);
            if (death == null || Math.abs(y - death.y) > 4) continue;
            double dx = x - death.x;
            double dz = z - death.z;
            if (dx * dx + dz * dz <= 1.5 * 1.5) return true;
        }
        return false;
    }

    public void prune(long tick) {
        deaths.values().removeIf(death -> tick - death.tick > 40);
    }

    public boolean isEmpty() {
        return deaths.isEmpty();
    }

    public void clear() {
        deaths.clear();
    }
}
