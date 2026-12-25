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

    private record Boss(Vec3 at, boolean own, Instant seen) {}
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
        bosses.put(mob.id(), new Boss(mob.position(), mob.ownedByPlayer(), now));
    }

    boolean own(Mob spawn, Instant now) {
        if (spawn.spawnedBy().isPresent()) {
            return spawn.ownedByPlayer();
        }
        Verdict known = verdicts.get(spawn.id());
        boolean own = known == null ? nearestIsOwn(spawn.position()) : known.own();
        verdicts.put(spawn.id(), new Verdict(own, now));
        return own;
    }

    private boolean nearestIsOwn(Vec3 at) {
        double best = reach;
        boolean own = false;
        for (Boss boss : bosses.values()) {
            double distance = boss.at().distanceTo(at);
            if (distance < best || distance == best && !boss.own()) {
                best = distance;
                own = boss.own();
            }
        }
        return own;
    }

    void forget(Instant now) {
        Instant oldest = now.minus(KEPT);
        bosses.values().removeIf(boss -> boss.seen().isBefore(oldest));
        verdicts.values().removeIf(verdict -> verdict.seen().isBefore(oldest));
    }
}
