package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.BorderWarning;
import java.util.Arrays;

final class ShadowAssassinCue {
    // Server warning time reported by SkyHanni, unverified until recorded.
    static final int JUMP_WARNING_TIME = 10000;
    static final int MERGE_MILLIS = 1500, GRACE_MILLIS = 3000, SEEN_MILLIS = 30000;
    static final int MAX_RANGE = 64;

    enum Decision { NOT_CUE, JOINING, BOSS, RESEND, UNSEEN, ALERT }

    // Last sighting within each selectable radius, so range changes apply immediately.
    private final long[] sightings = new long[MAX_RANGE + 1];
    private long joined, lastJump, jumps;
    private boolean boss;

    ShadowAssassinCue(long now) {
        join(now);
    }

    void join(long now) {
        joined = now;
        end();
    }

    void end() {
        boss = false;
        jumps = 0;
        Arrays.fill(sightings, Long.MIN_VALUE);
    }

    void enterBoss() {
        boss = true;
    }

    long jumps() {
        return jumps;
    }

    void sighting(long now, double distance) {
        if (distance <= MAX_RANGE) Arrays.fill(sightings, (int) Math.ceil(distance), sightings.length, now);
    }

    boolean seen(long now, int range) {
        return sightings[range] >= now - SEEN_MILLIS;
    }

    Decision accept(BorderWarning event, boolean dungeon, boolean bossRooms, boolean requireSeen, int range) {
        if (!event.initialize() || event.warningTime() != JUMP_WARNING_TIME || !dungeon) return Decision.NOT_CUE;
        long now = event.atMillis();
        if (now - joined < GRACE_MILLIS) return Decision.JOINING;
        if (boss && !bossRooms) return Decision.BOSS;
        if (jumps > 0 && now - lastJump < MERGE_MILLIS) return Decision.RESEND;
        lastJump = now;
        jumps++;
        return requireSeen && !seen(now, range) ? Decision.UNSEEN : Decision.ALERT;
    }
}
