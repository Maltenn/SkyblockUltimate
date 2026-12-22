package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.OptionalInt;

/** Session knowledge only. A family can be misleading for buffed or event variants. */
final class MaxHealthBook {
    record Estimate(long value, boolean exact) {}
    private record Family(String name, OptionalInt level) {}
    private static final class Peak {
        long health;
        Instant seen;
    }

    private static final class History {
        long highest;
        long exact;
    }

    private final LinkedHashMap<Family, History> families = new LinkedHashMap<>();
    private final LinkedHashMap<Integer, Peak> individuals = new LinkedHashMap<>();

    void clear() {
        families.clear();
        individuals.clear();
    }

    void prune(Instant now) {
        Instant cutoff = now.minusSeconds(10);
        individuals.values().removeIf(peak -> !peak.seen.isAfter(cutoff));
    }

    void observe(Mob mob, Instant now) {
        long hp = mob.health().orElseThrow();
        Integer id = mob.id();
        Peak peak = individuals.get(id);
        if (peak == null) peak = new Peak();
        peak.health = Math.max(peak.health, hp);
        peak.seen = now;
        individuals.putLast(id, peak);
        if (individuals.size() > 4096) {
            individuals.pollFirstEntry();
        }
        History history = families.computeIfAbsent(new Family(mob.name(), mob.level()), ignored -> new History());
        history.highest = Math.max(history.highest, hp);
        history.exact = Math.max(history.exact, mob.maxHealth().orElse(0));
        if (families.size() > 512) {
            families.pollFirstEntry();
        }
    }

    Estimate max(Mob mob) {
        if (mob.maxHealth().isPresent()) {
            return new Estimate(mob.maxHealth().getAsLong(), true);
        }
        long hp = mob.health().orElseThrow();
        History history = families.get(new Family(mob.name(), mob.level()));
        if (history != null && history.exact > 0 && history.exact >= hp) {
            return new Estimate(history.exact, true);
        }
        Peak peak = individuals.get(mob.id());
        long highest = peak == null ? hp : Math.max(hp, peak.health);
        return new Estimate(history == null ? highest : Math.max(highest, history.highest), false);
    }
}
