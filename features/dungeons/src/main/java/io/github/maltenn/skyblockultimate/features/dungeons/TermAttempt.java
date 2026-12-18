package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.Optional;

final class TermAttempt {
    record Finish(TermKind kind, long start, long end) {
        long millis() { return end - start; }
    }

    private TermKind kind;
    private long start;
    private Long closed;

    /** Only true opens reach here. Content changes (including board resets) are irrelevant. */
    boolean open(TermKind next, long now) {
        boolean resume = next == kind && closed != null && now - closed <= 500;
        if (!resume) start = now;
        kind = next;
        closed = null;
        return !resume;
    }

    void close(long now) {
        if (kind != null && closed == null) closed = now;
    }

    void expire(long now) {
        if (closed != null && now - closed > 1500) kind = null;
    }

    Optional<Finish> finish(String self, String player, String action, long now) {
        expire(now);
        if (kind == null || self.isEmpty() || !self.equalsIgnoreCase(player)
                || !"activated a terminal".equals(action)) return Optional.empty();
        var result = new Finish(kind, start, closed == null ? now : Math.min(now, closed));
        kind = null;
        return Optional.of(result);
    }
}
