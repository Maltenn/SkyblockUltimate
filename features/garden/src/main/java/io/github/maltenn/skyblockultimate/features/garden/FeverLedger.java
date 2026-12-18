package io.github.maltenn.skyblockultimate.features.garden;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class FeverLedger {
    static final String UNKNOWN = "Unknown";
    private static final long GRACE = 3000;
    record Fever(String crop, long start, long end, long breaksDuring, Map<String, Long> drops) {}
    record Finish(Fever fever, boolean timeout) {}
    record Drop(String crop, String tier, String item, long amount) {}

    private final List<Fever> history = new ArrayList<>();
    private final Map<String, Long> starts = new HashMap<>();
    private final Map<String, Long> outside = new HashMap<>();
    private final Map<String, Long> items = new HashMap<>();
    private final Map<String, Long> tiers = new LinkedHashMap<>();
    private final List<Drop> unmatched = new ArrayList<>();
    private String crop;
    private long start;
    private long endsAt;
    private long breaks;
    private long during;
    private long elapsed;

    Finish start(String name, long seconds, long now) {
        Finish old = interrupt(now);
        crop = name == null || name.isBlank() ? UNKNOWN : name;
        starts.merge(crop, 1L, Long::sum);
        start = now;
        endsAt = now + seconds * 1000;
        breaks = 0;
        items.clear();
        return old;
    }

    Finish end(long now) {
        return close(now, !active(now));
    }

    Finish interrupt(long now) {
        return close(now, true);
    }

    Finish expire(long now) {
        return active(now) ? null : interrupt(now);
    }

    private Finish close(long now, boolean timeout) {
        if (crop == null) return null;
        // Grace waits for a late cure message, never adds bonus time.
        long end = Math.clamp(now, start, endsAt);
        Fever fever = new Fever(crop, start, end, breaks, Map.copyOf(items));
        history.add(fever);
        elapsed += end - start;
        crop = null;
        return new Finish(fever, timeout);
    }

    void broke(String name, long now) {
        if (!active(now)) {
            outside.merge(name, 1L, Long::sum);
            return;
        }
        if (UNKNOWN.equals(crop) && !UNKNOWN.equals(name)) {
            starts.compute(UNKNOWN, (key, count) -> count == 1 ? null : count - 1);
            crop = name;
            starts.merge(name, 1L, Long::sum);
        }
        breaks++;
        during++;
    }

    void drop(String tier, String item, long amount, long now) {
        tiers.merge(tier, 1L, Long::sum);
        if (active(now)) items.merge(item, amount, Long::sum);
        else unmatched.add(new Drop(UNKNOWN, tier, item, amount));
    }

    boolean active(long now) { return crop != null && now < endsAt + GRACE; }
    long remainingMillis(long now) { return active(now) ? Math.max(0, endsAt - now) : 0; }
    long duration() { return endsAt - start; }
    long elapsed(long now) { return elapsed + (crop == null ? 0 : Math.clamp(now - start, 0, duration())); }
    long count() { return history.size() + (crop == null ? 0L : 1L); }
    long count(String name) { return starts.getOrDefault(name, 0L); }
    long outside(String name) { return outside.getOrDefault(name, 0L); }
    long outside() { return outside.values().stream().mapToLong(Long::longValue).sum(); }
    long during() { return during; }
    Map<String, Long> tiers() { return new LinkedHashMap<>(tiers); }
    List<Drop> unknownDrops() { return List.copyOf(unmatched); }
    int unknownCount() { return unmatched.size(); }
}
