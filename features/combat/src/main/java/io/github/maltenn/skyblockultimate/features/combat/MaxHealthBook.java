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
        /** The family this mob was last seen as, so it is not looked up by name five times a second. */
        Family family;
        History history;
        Estimate shown;

        boolean fits(Mob mob) {
            return history != null && !history.forgotten && family.name.equals(mob.name())
                    && family.level.equals(mob.level());
        }

        Estimate estimate(long value, boolean exact) {
            if (shown == null || shown.value != value || shown.exact != exact) shown = new Estimate(value, exact);
            return shown;
        }
    }

    private static final class History {
        long highest;
        long exact;
        boolean forgotten;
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
        if (!peak.fits(mob)) {
            peak.family = new Family(mob.name(), mob.level());
            peak.history = families.computeIfAbsent(peak.family, ignored -> new History());
        }
        History history = peak.history;
        history.highest = Math.max(history.highest, hp);
        history.exact = Math.max(history.exact, mob.maxHealth().orElse(0));
        if (families.size() > 512) {
            families.pollFirstEntry().getValue().forgotten = true;
        }
    }

    Estimate max(Mob mob) {
        Peak peak = individuals.get(mob.id());
        if (mob.maxHealth().isPresent()) {
            return estimate(peak, mob.maxHealth().getAsLong(), true);
        }
        long hp = mob.health().orElseThrow();
        History history = peak != null && peak.fits(mob) ? peak.history
                : families.get(new Family(mob.name(), mob.level()));
        if (history != null && history.exact > 0 && history.exact >= hp) {
            return estimate(peak, history.exact, true);
        }
        long highest = peak == null ? hp : Math.max(hp, peak.health);
        return estimate(peak, history == null ? highest : Math.max(highest, history.highest), false);
    }

    private static Estimate estimate(Peak peak, long value, boolean exact) {
        return peak == null ? new Estimate(value, exact) : peak.estimate(value, exact);
    }
}
