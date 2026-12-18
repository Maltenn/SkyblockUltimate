package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.EnumMap;
import java.util.List;
import java.util.Optional;

final class ArachneCountdown {
    static final Vec3 ALTAR = new Vec3(-283, 51, -179);
    static final int RADIUS = 30;
    enum Kind { UNKNOWN, CALLING, CRYSTAL, CRYSTAL_SHORT, CRYSTAL_LONG }
    record Range(long minSeconds, long maxSeconds) {}
    record Sample(Kind kind, long seconds) {}

    private final EnumMap<Kind, Long> medians = new EnumMap<>(Kind.class);
    private Kind pending;
    private long placedAt;
    private long burst;
    private int dust;
    private long threshold = 20;

    void placed(Kind kind, long now) {
        pending = kind;
        placedAt = now;
        dust = 0;
    }

    void threshold(long value) { threshold = value; }
    boolean refining() { return pending == Kind.CRYSTAL; }
    boolean exact() { return pending != null && medians.containsKey(pending); }

    void particle(Vec3 pos, long now) {
        if (!refining() || now - placedAt < 3000 || pos.distanceTo(ALTAR) > RADIUS) return;
        finishBurst(now);
        if (!refining()) return;
        if (dust == 0) burst = now;
        dust++;
    }

    private void finishBurst(long now) {
        if (refining() && dust > 0 && now - burst >= 60) {
            pending = dust <= threshold ? Kind.CRYSTAL_SHORT : Kind.CRYSTAL_LONG;
        }
    }

    void learned(Kind kind, List<Long> samples) {
        var sorted = samples.stream().filter(n -> n >= 5 && n <= 90).sorted().toList();
        int n = sorted.size();
        if (n < 2) medians.remove(kind);
        else medians.put(kind, (sorted.get((n - 1) / 2) + sorted.get(n / 2) + 1) / 2);
    }

    Optional<Range> remaining(long now) {
        if (pending == null) return Optional.empty();
        finishBurst(now);
        long calling = medians.getOrDefault(Kind.CALLING, 19L);
        long shortDelay = medians.getOrDefault(Kind.CRYSTAL_SHORT, 21L);
        long longDelay = medians.getOrDefault(Kind.CRYSTAL_LONG, 37L);
        Range window = switch (pending) {
            case CALLING -> new Range(calling, calling);
            case CRYSTAL_SHORT -> new Range(shortDelay, shortDelay);
            case CRYSTAL_LONG -> new Range(longDelay, longDelay);
            case CRYSTAL -> new Range(Math.min(shortDelay, longDelay), Math.max(shortDelay, longDelay));
            case UNKNOWN -> new Range(19, 37);
        };
        long elapsed = Math.max(0, now - placedAt) / 1000;
        if (elapsed >= window.maxSeconds + 10) {
            clear();
            return Optional.empty();
        }
        return Optional.of(new Range(Math.max(0, window.minSeconds - elapsed),
                Math.max(0, window.maxSeconds - elapsed)));
    }

    Optional<Sample> arrived(long now) {
        finishBurst(now);
        Kind kind = pending;
        clear();
        long elapsed = now - placedAt;
        if (kind == null || kind == Kind.UNKNOWN || elapsed < 5000 || elapsed > 90000) return Optional.empty();
        // Without dust, assign the observation to the nearer of the two baseline delays.
        if (kind == Kind.CRYSTAL) kind = elapsed <= 29000 ? Kind.CRYSTAL_SHORT : Kind.CRYSTAL_LONG;
        return Optional.of(new Sample(kind, Math.round(elapsed / 1000.0)));
    }

    void clear() { pending = null; }
}
