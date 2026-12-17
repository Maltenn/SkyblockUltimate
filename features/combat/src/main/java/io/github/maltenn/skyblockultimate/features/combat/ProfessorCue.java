package io.github.maltenn.skyblockultimate.features.combat;

final class ProfessorCue {
    private long started, deadline;
    private boolean running, fired;

    void start(long now, long delayMs) {
        started = now;
        deadline = now + delayMs;
        running = true;
        fired = false;
    }

    void adjust(long now, long delayMs) {
        if (active(now) && !fired) deadline = started + delayMs;
    }

    // Round up to the next tenth so the display never calls for an early cast.
    long secondsLeft(long now) {
        return running ? Math.max(0, deadline - now + 99) / 100 : 0;
    }

    boolean due(long now) {
        if (!active(now) || fired || now < deadline) return false;
        fired = true;
        return true;
    }

    boolean active(long now) { return running && now < deadline + 3000; }
    void clear() { running = false; }
}
