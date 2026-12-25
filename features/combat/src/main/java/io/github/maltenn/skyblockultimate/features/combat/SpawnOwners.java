package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * Whose boss called a mob: a Demonlord's demons, Sven's pups. The mob's own owner line decides. Without one, the
 * nearest boss at first sight does, and a mob that no boss of yours stood close to is never called yours.
 */
final class SpawnOwners {
    static final Duration KEPT = Duration.ofSeconds(10);

    /** @param owned whether its owner line was ever read; without it nobody knows whose it is */
    private record Boss(Vec3 at, boolean owned, boolean own, Instant seen) {}
    private record Verdict(boolean own, Instant seen) {}

    private final double reach;
    private final Map<Integer, Boss> bosses = new HashMap<>();
    private final Map<Integer, Verdict> verdicts = new HashMap<>();

    /** @param reach how far from its boss a spawn can be when first seen */
    SpawnOwners(double reach) {
        this.reach = reach;
    }

    /** Call for every mob of a read before asking about spawns: a boss can hide while they fight. */
    void boss(Mob mob, Instant now) {
        // A read can miss the owner line. Whose boss it is does not change with that.
        Boss last = mob.spawnedBy().isPresent() ? null : bosses.get(mob.id());
        bosses.put(mob.id(), last == null ? new Boss(mob.position(), mob.spawnedBy().isPresent(), mob.ownedByPlayer(), now)
                : new Boss(mob.position(), last.owned(), last.own(), now));
    }

    boolean own(Mob spawn, Instant now) {
        if (spawn.spawnedBy().isPresent()) {
            return spawn.ownedByPlayer();
        }
        Verdict known = verdicts.get(spawn.id());
        Boss nearest = known == null ? nearest(spawn.position()) : null;
        if (nearest != null && !nearest.owned()) {
            return false; // Ask again once its owner line was read.
        }
        boolean own = known == null ? nearest != null && nearest.own() : known.own();
        verdicts.put(spawn.id(), new Verdict(own, now));
        return own;
    }

    private Boss nearest(Vec3 at) {
        double best = reach;
        Boss found = null;
        for (Boss boss : bosses.values()) {
            double distance = boss.at().distanceTo(at);
            if (distance < best || distance == best && !boss.own()) {
                best = distance;
                found = boss;
            }
        }
        return found;
    }

    void forget(Instant now) {
        Instant oldest = now.minus(KEPT);
        bosses.values().removeIf(boss -> boss.seen().isBefore(oldest));
        verdicts.values().removeIf(verdict -> verdict.seen().isBefore(oldest));
    }
}
