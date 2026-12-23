package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import java.time.Instant;
import java.util.LinkedHashMap;

/**
 * An estimate: other players' hits count too. Offering candidates nearest first favours
 * the player's melee target when several health readings fall together.
 */
final class TargetPicker {
    private static final class Reading {
        long health;
        Instant seen;
        Instant firstDrop;
        Instant dropped;
    }
    private final LinkedHashMap<Integer, Reading> readings = new LinkedHashMap<>();
    private Mob target;
    private Mob nearestDrop;
    private boolean seen;
    private boolean excluded;
    private Instant read;
    private Instant forgotten;

    /** Readings up to this time are too old. Worked out once per update. */
    private Instant forgotten(Instant now) {
        if (now != read) {
            read = now;
            forgotten = now.minusSeconds(10);
        }
        return forgotten;
    }

    static boolean eligible(Mob mob, boolean ownBoss, boolean others) {
        return mob.health().isPresent() && mob.box().isPresent()
                && (ownBoss || !mob.boss() || !mob.ownedByPlayer())
                && (others || mob.spawnedBy().isEmpty() || mob.ownedByPlayer());
    }

    void clear() {
        readings.clear();
        target = null;
        begin();
    }

    void begin() {
        nearestDrop = null;
        seen = false;
        excluded = false;
    }

    void offer(Mob mob, boolean eligible, double distance, long range, Instant now) {
        boolean current = target != null && target.id() == mob.id();
        if (!eligible || distance > range) {
            readings.remove(mob.id());
            excluded |= current;
            return;
        }
        Integer id = mob.id();
        Reading reading = readings.get(id);
        long hp = mob.health().orElseThrow();
        if (reading == null || !reading.seen.isAfter(forgotten(now))) {
            reading = new Reading();
            reading.health = hp;
        }
        boolean drop = hp < reading.health;
        if (drop) {
            if (reading.firstDrop == null) reading.firstDrop = now;
            reading.dropped = now;
        }
        reading.health = hp;
        reading.seen = now;
        readings.putLast(id, reading);
        if (current) {
            target = mob;
            seen = true;
        }
        if (drop && nearestDrop == null && hp > 0) {
            nearestDrop = mob;
        }
    }

    boolean missing() {
        return target != null && !seen && !excluded;
    }

    Instant firstDrop() {
        return readings.get(target.id()).firstDrop;
    }

    boolean dead() {
        return seen && target.health().orElseThrow() == 0;
    }

    Mob finish(Instant now) {
        Reading old = target == null ? null : readings.get(target.id());
        if (old == null || old.health == 0 || old.dropped == null
                || !now.isBefore(old.seen.plusSeconds(1))
                || !now.isBefore(old.dropped.plusSeconds(6))
                || nearestDrop != null && !now.isBefore(old.dropped.plusMillis(1500))) {
            target = nearestDrop;
        }
        Instant cutoff = forgotten(now);
        while (!readings.isEmpty() && (readings.size() > 4096
                || !readings.firstEntry().getValue().seen.isAfter(cutoff))) {
            readings.pollFirstEntry();
        }
        return target;
    }

    void died(int id) {
        readings.remove(id);
        if (target != null && target.id() == id) {
            target = null;
        }
    }
}
