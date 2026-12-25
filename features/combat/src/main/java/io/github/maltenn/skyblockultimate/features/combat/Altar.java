package io.github.maltenn.skyblockultimate.features.combat;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

final class Altar {
    record Fight(DragonKind kind, long mine, long total, Map<String, Long> others, long unknown, boolean late) {
        Fight {
            others = Collections.unmodifiableMap(new LinkedHashMap<>(others));
        }
    }

    private final Map<String, Long> others = new LinkedHashMap<>();
    private long mine;
    private long total;
    private Fight current;
    private Instant started;

    void mine(long eyes) {
        if (current != null) return;
        mine = Math.min(8, mine + 1);
        total(eyes);
    }

    void other(String player, long eyes) {
        if (current != null) return;
        others.merge(player, 1L, Long::sum);
        total(eyes);
    }

    void recovered() {
        if (current == null && mine > 0) {
            mine--;
            total--;
        }
    }

    /** The tab list comes after chat and may be a moment old, so it never takes an eye back. */
    void seen(long eyes) {
        if (eyes > total) total(eyes);
    }

    /** Eyes were placed while we were here, so a dragon the tab list shows before chat is not an old one. */
    boolean watched() { return total > 0; }

    void total(long eyes) {
        if (current != null) return;
        total = Math.clamp(eyes, 0L, 8L);
        mine = Math.min(mine, total);
        // If someone took an eye back, we cannot tell whose name to subtract.
        if (knownOthers() > total - mine) others.clear();
    }

    private long knownOthers() {
        return others.values().stream().mapToLong(Long::longValue).sum();
    }

    long unknown() {
        return Math.max(0, total - mine - knownOthers());
    }

    long mine() { return mine; }
    long total() { return total; }
    Map<String, Long> others() { return Collections.unmodifiableMap(others); }
    Fight current() { return current; }
    Instant started() { return started; }

    Optional<Fight> spawned(DragonKind kind, Instant now) {
        return spawned(kind, now, false);
    }

    Optional<Fight> spawned(DragonKind kind, Instant now, boolean late) {
        if (current != null || (started != null && now.isBefore(started.plusSeconds(30)))) return Optional.empty();
        total(8);
        started = now;
        current = new Fight(kind, mine, total, others, unknown(), late);
        return Optional.of(current);
    }

    void down() {
        started = null;
        reset();
    }

    // An egg can arrive without a down line. Keep the short duplicate guard in that case.
    void reset() {
        current = null;
        others.clear();
        mine = total = 0;
    }
}
