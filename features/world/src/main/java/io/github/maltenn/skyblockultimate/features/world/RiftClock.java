package io.github.maltenn.skyblockultimate.features.world;

import java.util.ArrayDeque;
import java.util.Locale;
import java.util.OptionalLong;

/** One visit. Only intervals between actual readings contribute to the drain estimate. */
final class RiftClock {
    private record Reading(long millis, long seconds, long jump) {}

    private final ArrayDeque<Reading> window = new ArrayDeque<>();
    private long max;
    private double rate = 1;

    long read(long now, long seconds) {
        long jump = 0;
        if (!window.isEmpty()) {
            Reading previous = window.getLast();
            long elapsed = now - previous.millis();
            if (elapsed < 0 || elapsed >= 5000) {
                window.clear();
                rate = 1;
            } else {
                long delta = seconds - previous.seconds();
                double residual = delta + rate * elapsed / 1000;
                if (delta != 0 && Math.abs(residual) >= 2) {
                    jump = Math.round(residual);
                }
            }
        }
        window.addLast(new Reading(now, seconds, jump));
        while (now - window.getFirst().millis() > 12_000) {
            window.removeFirst();
        }
        max = Math.max(max, seconds);
        Reading first = window.getFirst();
        long span = now - first.millis();
        if (span >= 4000) {
            long drain = first.seconds() - seconds;
            for (Reading reading : window) {
                if (reading != first) drain += reading.jump();
            }
            rate = Math.max(0, drain * 1000.0 / span);
        }
        return jump;
    }

    boolean hasReading() {
        return !window.isEmpty();
    }

    long seconds() {
        return window.getLast().seconds();
    }

    long max() {
        return max;
    }

    void resetMax() {
        max = window.isEmpty() ? 0 : seconds();
    }

    double rate() {
        return rate;
    }

    String state(long now) {
        if (window.isEmpty() || now - window.getLast().millis() >= 5000) return "stale";
        if (rate < 0.25) return "paused";
        return rate < 0.75 ? "slow" : "draining";
    }

    OptionalLong realSeconds(long now) {
        if (rate < 0.25 || state(now).equals("stale")) return OptionalLong.empty();
        return OptionalLong.of(Math.round(seconds() / rate));
    }

    static String format(long seconds) {
        return seconds < 3600
                ? String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
                : String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
    }
}
