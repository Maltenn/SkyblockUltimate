package io.github.maltenn.skyblockultimate.features.garden;

import java.util.Map;
import java.util.OptionalLong;

final class GreenhouseClock {
    static final String DUE = "next_stage_at";
    static final String NOTIFIED = "notified";

    private OptionalLong dueAtMillis = OptionalLong.empty();
    private boolean notified;

    boolean read(long nowMs, long seconds) {
        long due = nowMs + seconds * 1000;
        boolean moved = dueAtMillis.isEmpty() || Math.abs(due - dueAtMillis.getAsLong()) > 5000;
        dueAtMillis = OptionalLong.of(due);
        notified = false;
        return moved;
    }

    OptionalLong left(long nowMs) {
        if (dueAtMillis.isEmpty()) return OptionalLong.empty();
        return OptionalLong.of(Math.max(0, Math.ceilDiv(dueAtMillis.getAsLong() - nowMs, 1000)));
    }

    boolean dueNow(long nowMs) {
        return dueAtMillis.isPresent() && nowMs >= dueAtMillis.getAsLong();
    }

    long overdueSeconds(long nowMs) {
        return Math.max(0, nowMs - dueAtMillis.orElse(nowMs)) / 1000;
    }

    boolean takeAlert(long nowMs) {
        if (notified || !dueNow(nowMs)) return false;
        notified = true;
        return true;
    }

    boolean stale(long nowMs, long hours) {
        return dueNow(nowMs) && nowMs - dueAtMillis.getAsLong() > hours * 3_600_000;
    }

    void restore(String dueLabel, String notifiedLabel) {
        try {
            dueAtMillis = OptionalLong.of(Long.parseLong(dueLabel));
        } catch (NumberFormatException ignored) {
            dueAtMillis = OptionalLong.empty();
        }
        notified = Boolean.parseBoolean(notifiedLabel);
    }

    Map<String, String> labels() {
        return dueAtMillis.isEmpty() ? Map.of() : Map.of(DUE, Long.toString(dueAtMillis.getAsLong()),
                NOTIFIED, Boolean.toString(notified));
    }
}
