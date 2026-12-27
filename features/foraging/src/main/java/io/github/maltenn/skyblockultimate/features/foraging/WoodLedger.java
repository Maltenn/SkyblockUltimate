package io.github.maltenn.skyblockultimate.features.foraging;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;

/** One continuous visit. Durable session counters live in the tracker. */
final class WoodLedger {
    private record Gain(long at, String type, long count) {}
    /** Logs that left the inventory and may show up again. */
    private record Moved(long at, String type, long count, boolean stored) {}

    /** A compactor takes 160 at once. Logs that came in the same tick hide a part of it, so half is enough. */
    private static final long COMPACTED = 80;
    /** What it makes comes in the same moment. */
    private static final long COMPACTING = 1_000;
    /** No sack message sums up more than this. */
    private static final long SACK_SPAN = 65_000;

    private final List<Moved> moved = new ArrayList<>();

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

    /**
     * @param menu a menu was open since the last reading, so what is new came out of it
     * @param sacks it was one of the sacks, so what is gone lies there now
     */
    Map<String, Long> inventory(Map<String, Long> reading, long now, boolean menu, boolean sacks) {
        var old = previous;
        previous = Map.copyOf(reading);
        if (old == null) return Map.of();
        moved.removeIf(logs -> now - logs.at() > SACK_SPAN);
        old.forEach((type, count) -> {
            long gone = count - reading.getOrDefault(type, 0L);
            if (menu ? sacks && gone > 0 : gone >= COMPACTED) moved.add(new Moved(now, type, gone, menu));
        });
        if (menu || !gate(now)) return Map.of();
        var gains = new LinkedHashMap<String, Long>();
        reading.forEach((type, count) -> {
            long delta = count - old.getOrDefault(type, 0L);
            if (delta > 0) delta -= again(type, delta, now - COMPACTING, false);
            if (delta > 0) gains.put(type, delta);
        });
        return gains;
    }

    /** What the sacks took in since then, less what was in the inventory before and is counted already. */
    Map<String, Long> sack(Map<String, Long> net, long since) {
        var gains = new LinkedHashMap<String, Long>();
        net.forEach((type, count) -> {
            long fresh = count > 0 ? count - again(type, count, since, true) : 0;
            if (fresh > 0) gains.put(type, fresh);
        });
        return gains;
    }

    /** How many of these only moved. They are used up by it. */
    private long again(String type, long count, long since, boolean stored) {
        long same = 0;
        for (int i = 0; i < moved.size() && same < count; i++) {
            Moved logs = moved.get(i);
            if (logs.at() < since || logs.stored() && !stored || !logs.type().equals(type)) continue;
            long part = Math.min(count - same, logs.count());
            same += part;
            moved.set(i, new Moved(logs.at(), type, logs.count() - part, logs.stored()));
        }
        moved.removeIf(logs -> logs.count() == 0);
        return same;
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
