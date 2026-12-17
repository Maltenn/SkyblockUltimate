package io.github.maltenn.skyblockultimate.features.foraging;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.OptionalLong;

/** One continuous visit. Durable session counters live in the tracker. */
final class WoodLedger {
    private record Gain(long at, String type, long count) {}

    private final ArrayDeque<Gain> window = new ArrayDeque<>();
    private final Map<String, Long> counts = new LinkedHashMap<>();
    private long total;
    private final Map<String, Long> last = new LinkedHashMap<>();
    private Map<String, Long> previous;
    private Long xpAt, choppingAt, lastGain;
    private boolean chopping;
    private long guard = 15_000, span = 60_000, pause = 20_000;

    void configure(long guardSeconds, long liveSeconds, long pauseSeconds) {
        guard = guardSeconds * 1000;
        span = liveSeconds * 1000;
        pause = pauseSeconds * 1000;
    }

    void xp(long now) {
        xpAt = now;
        choppingAt = now;
    }

    void chopping(boolean active, long now) {
        if (active || chopping) choppingAt = now;
        chopping = active;
    }

    boolean gate(long now) {
        return guard == 0 || chopping || xpAt != null && now - xpAt <= guard;
    }

    Map<String, Long> inventory(Map<String, Long> reading, long now) {
        var old = previous;
        previous = Map.copyOf(reading);
        if (old == null || !gate(now)) return Map.of();
        var gains = new LinkedHashMap<String, Long>();
        reading.forEach((type, count) -> {
            long delta = count - old.getOrDefault(type, 0L);
            if (delta > 0) gains.put(type, delta);
        });
        return gains;
    }

    Map<String, Long> sack(Map<String, Long> net) {
        var gains = new LinkedHashMap<String, Long>();
        net.forEach((type, count) -> {
            if (count > 0) gains.put(type, count);
        });
        return gains;
    }

    boolean sackGate(long now) {
        return guard == 0 || chopping || choppingAt != null && now - choppingAt <= 30_000;
    }

    void clearLive() {
        lastGain = null;
        window.clear();
        counts.clear();
        total = 0;
        last.clear();
    }

    void record(String type, long count, long now) {
        lastGain = now;
        last.put(type, now);
        window.addLast(new Gain(now, type, count));
        counts.merge(type, count, Long::sum);
        total += count;
        prune(now);
    }

    private void prune(long now) {
        while (!window.isEmpty() && window.getFirst().at() <= now - span) {
            Gain expired = window.removeFirst();
            counts.merge(expired.type(), -expired.count(), Long::sum);
            total -= expired.count();
        }
    }

    OptionalLong live(String type, long now) {
        prune(now);
        Long at = type == null ? lastGain : last.get(type);
        if (at == null || now - at > pause) return OptionalLong.empty();
        long count = type == null ? total : counts.getOrDefault(type, 0L);
        return OptionalLong.of(Math.round(count * 3_600_000.0 / span));
    }

    OptionalLong liveTotal(long now) {
        return live(null, now);
    }
}
