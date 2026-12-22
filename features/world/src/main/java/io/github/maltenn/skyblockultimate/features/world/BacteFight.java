package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;

final class BacteFight {
    int phase;
    int id = -1;
    long health, max;
    boolean participant;
    boolean baseline = true;
    private long seen, start = -1;
    private int dead = -1;

    boolean read(Mob boss, Vec3 feet, long now) {
        expire(now);
        boolean first = baseline;
        baseline = false;
        if (boss == null || boss.id() == dead) {
            health = max = 0;
            return false;
        }
        int next = boss.name().length();
        if (next < phase) return false; // Tag can lag behind the announcement.
        if (next == 1 && phase == 0 && !first) start = now;
        boolean up = next > phase;
        phase = next;
        seen = now;
        if (boss.box().isPresent()) id = boss.id();
        else if (up) id = -1;
        health = boss.health().orElse(0);
        max = boss.maxHealth().orElse(0);
        if (feet != null && feet.distanceTo(boss.position()) <= 20) participant = true;
        return up && !first;
    }

    boolean grow(int next, long now) {
        expire(now);
        if (next <= phase) return false;
        phase = next;
        seen = now;
        id = -1;
        health = max = 0;
        return !baseline;
    }

    boolean expire(long now) {
        if (phase == 0 || now - seen < 5000) return false;
        clear();
        return true;
    }

    boolean death(int body, long now) {
        expire(now);
        if (body != id || id == -1) return false;
        id = -1;
        if (phase != 5) return false;
        dead = body;
        return true;
    }

    long elapsed(long now) { return start < 0 ? -1 : now - start; }

    void clear() {
        phase = 0;
        id = -1;
        health = max = 0;
        participant = false;
        start = -1;
    }
}
