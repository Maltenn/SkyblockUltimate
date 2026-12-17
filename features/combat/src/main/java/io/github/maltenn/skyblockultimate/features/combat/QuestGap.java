package io.github.maltenn.skyblockultimate.features.combat;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

final class QuestGap {
    record End(String reason, String boss, Instant at) {}

    private End end;
    private boolean reminded;

    void ended(String reason, String boss, Instant now) {
        end = new End(reason, boss, now);
        reminded = false;
    }

    void started(Instant now) {
        if (end != null && !now.isBefore(end.at)) reset();
    }

    boolean open() { return end != null; }

    void sidebar(String progress, Instant now) {
        if (!progress.isBlank() && !progress.equals(SlayerTracker.SLAY)) started(now);
    }

    Optional<End> due(Instant now, long delay) {
        if (end == null || reminded || now.isBefore(end.at.plusSeconds(delay))) return Optional.empty();
        reminded = true;
        return Optional.of(end);
    }

    Optional<Long> secondsWithoutQuest(Instant now) {
        return end == null ? Optional.empty() : Optional.of(Math.max(0, Duration.between(end.at, now).toSeconds()));
    }

    void reset() {
        end = null;
        reminded = false;
    }
}
