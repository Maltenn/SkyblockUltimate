package io.github.maltenn.skyblockultimate.features.combat;

import java.util.LinkedHashMap;
import java.util.OptionalInt;

/** Smallest unclassified maximum for each family on this island and server. */
final class NormalHealth {
    private record Family(String name, int level) {}

    private final LinkedHashMap<Family, Long> minimum = new LinkedHashMap<>();

    void observe(String baseName, OptionalInt level, long maxHealth) {
        if (level.isEmpty() || maxHealth <= 0) {
            return;
        }
        minimum.merge(new Family(baseName, level.getAsInt()), maxHealth, Math::min);
        if (minimum.size() > 512) {
            minimum.pollFirstEntry();
        }
    }

    OptionalInt ratio(String baseName, OptionalInt level, long maxHealth) {
        if (level.isPresent()) {
            Long normal = minimum.get(new Family(baseName, level.getAsInt()));
            if (normal != null) {
                double actual = (double) maxHealth / normal;
                int nearest = (int) Math.round(actual);
                if ((nearest == 3 || nearest == 4 || nearest == 12)
                        && actual >= nearest * 0.99 && actual <= nearest * 1.01) {
                    return OptionalInt.of(nearest);
                }
            }
        }
        return OptionalInt.empty();
    }

    void clear() {
        minimum.clear();
    }
}
