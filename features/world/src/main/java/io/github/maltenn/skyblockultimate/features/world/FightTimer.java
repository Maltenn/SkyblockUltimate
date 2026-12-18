package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.RareBook.Owner;
import java.util.OptionalLong;

/** One continuous fight, including time in phases with no readable health. */
final class FightTimer {
    int id;
    final RareKind kind;
    Owner owner;
    final long firstSeen;
    final long hatchMillis;
    Vec3 position;
    boolean tagOnly;
    long suspended = -1;
    long caught = -1;
    long health = -1;
    private long undamaged = -1;
    private long start = -1;

    FightTimer(RareBook.Encounter e, long hatchMillis) {
        id = e.id();
        kind = e.kind();
        owner = e.owner();
        firstSeen = e.firstSeen();
        position = e.lastPosition();
        this.hatchMillis = hatchMillis;
    }

    void observe(OptionalLong reading, OptionalLong max, long now) {
        if (reading.isEmpty() || reading.getAsLong() == 0) return;
        long previous = health;
        health = reading.getAsLong();
        if (started()) return;
        if (previous < 0 && max.isPresent() && health < max.getAsLong()) start = firstSeen;
        else if (health < previous) start = now;
        else if (max.isEmpty() || health == max.getAsLong()) undamaged = now;
    }

    boolean started() { return start >= 0; }
    boolean full() { return undamaged >= 0; }
    boolean oneHit() { return !started() && full(); }
    long alive(long now) { return Math.max(0, now - firstSeen); }
    long millis(long now) {
        return Math.max(0, now - (started() ? start : oneHit() ? undamaged : firstSeen));
    }
}
