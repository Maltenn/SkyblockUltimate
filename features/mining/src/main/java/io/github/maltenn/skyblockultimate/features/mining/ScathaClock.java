package io.github.maltenn.skyblockultimate.features.mining;

final class ScathaClock {
    private long spawnedAt = -1;
    private long pendingSince = -1;
    private long cooldownSeconds = 30;

    void cooldownSeconds(long seconds) {
        cooldownSeconds = seconds;
    }

    void onSpawnLine(long nowMs) {
        spawnedAt = pendingSince = nowMs;
    }

    boolean started() {
        return spawnedAt >= 0;
    }

    boolean pending() {
        return pendingSince >= 0;
    }

    boolean expired(long nowMs) {
        return pending() && nowMs - pendingSince >= 3000;
    }

    void resolved() {
        pendingSince = -1;
    }

    long left(long nowMs) {
        return started() ? Math.max(0, cooldownSeconds - Math.max(0, nowMs - spawnedAt) / 1000) : 0;
    }

    boolean ready(long nowMs) {
        return started() && left(nowMs) == 0;
    }

    void clear() {
        spawnedAt = pendingSince = -1;
    }
}
