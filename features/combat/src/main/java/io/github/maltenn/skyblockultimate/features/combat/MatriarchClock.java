package io.github.maltenn.skyblockultimate.features.combat;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.StringTokenizer;

final class MatriarchClock {
    private static final ZoneId EASTERN = ZoneId.of("America/New_York");

    enum State { UNKNOWN, READY, CLEARED, COOLDOWN }

    private State state = State.UNKNOWN;
    private Instant until;
    private Instant reset;
    private Instant lastLine;
    private long today;

    static Instant nextReset(Instant now) {
        var evening = now.atZone(EASTERN).toLocalDate().atTime(20, 0).atZone(EASTERN);
        return evening.toInstant().isAfter(now) ? evening.toInstant() : evening.plusDays(1).toInstant();
    }

    State state() {
        return state;
    }

    long today() {
        return today;
    }

    long remaining(Instant now) {
        if (until == null || !now.isBefore(until)) return 0;
        return Duration.between(now, until).minusNanos(1).toSeconds() + 1;
    }

    boolean remind(Instant now) {
        if (remaining(now) == 0 || lastLine != null && now.isBefore(lastLine.plusSeconds(300))) return false;
        lastLine = now;
        return true;
    }

    /** Returns the reason only on the transition, so loading a profile can consume it silently. */
    String advance(Instant now) {
        if (reset == null || !now.isBefore(reset)) {
            today = 0;
            reset = nextReset(now);
        }
        if (until == null || now.isBefore(until)) return null;
        String reason = state == State.CLEARED ? "reset" : "cooldown";
        enter();
        return reason;
    }

    void enter() {
        state = State.READY;
        until = null;
    }

    void collect(long count) {
        today += count;
    }

    void clear(Instant now) {
        state = State.CLEARED;
        until = nextReset(now);
    }

    void die(Instant now, long minutes) {
        if (state == State.CLEARED) return; // No pearls left today, so ten minutes bring none back.
        state = State.COOLDOWN;
        until = now.plusSeconds(minutes * 60);
    }

    String save() {
        return state + " " + (until == null ? "-" : until) + " " + reset + " " + today
                + " " + (lastLine == null ? "-" : lastLine);
    }

    static MatriarchClock restore(String label, Instant now) {
        var clock = new MatriarchClock();
        if (!label.isEmpty()) {
            try {
                var parts = new StringTokenizer(label);
                clock.state = State.valueOf(parts.nextToken());
                String deadline = parts.nextToken();
                if (!deadline.equals("-")) clock.until = Instant.parse(deadline);
                clock.reset = Instant.parse(parts.nextToken());
                clock.today = Long.parseLong(parts.nextToken());
                String reminder = parts.nextToken();
                if (!reminder.equals("-")) clock.lastLine = Instant.parse(reminder);
                boolean waiting = clock.state == State.CLEARED || clock.state == State.COOLDOWN;
                if (parts.hasMoreTokens() || clock.today < 0 || waiting != (clock.until != null)
                        || clock.state == State.CLEARED && !clock.reset.equals(clock.until)) {
                    clock = new MatriarchClock();
                }
            } catch (IllegalArgumentException | java.time.DateTimeException | java.util.NoSuchElementException invalid) {
                clock = new MatriarchClock();
            }
        }
        clock.advance(now);
        return clock;
    }
}
