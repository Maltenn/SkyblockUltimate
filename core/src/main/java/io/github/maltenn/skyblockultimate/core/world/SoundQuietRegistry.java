package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Merge on subscription changes so playback only needs a lookup for unrelated ids. */
public final class SoundQuietRegistry {
    private final Map<Object, Map<String, Integer>> subscriptions = new HashMap<>();
    private final Map<String, Integer> gaps = new HashMap<>();
    private final Map<String, Long> last = new HashMap<>();
    private final Map<String, Long> counts = new HashMap<>();

    private final Map<Object, Sounds.Level> levels = new HashMap<>();
    private volatile boolean adjusting;
    private final Map<Object, Precise> exact = new HashMap<>();
    private volatile boolean precise;

    private record Precise(Sounds.Exact rule, Map<String, Long> last) {}

    public synchronized Subscription add(Sounds.Exact rule) {
        Object key = new Object();
        exact.put(key, new Precise(rule, new HashMap<>()));
        precise = true;
        return () -> removeExact(key);
    }

    private synchronized void removeExact(Object key) {
        exact.remove(key);
        precise = !exact.isEmpty();
    }

    /** Whether this id needs its volume and pitch read. */
    public boolean wantsExact(String id) {
        if (!precise) return false;
        synchronized (this) {
            for (var entry : exact.values()) if (entry.rule().ids().contains(id)) return true;
            return false;
        }
    }

    /** Every matching rule has to let the play through. A mute never spends another rule's turn. */
    public synchronized boolean allowExact(String id, float volume, float pitch, long nowMs) {
        boolean stopped = false;
        for (var entry : exact.values()) {
            var rule = entry.rule();
            if (!rule.ids().contains(id) || !rule.matches(volume, pitch)) continue;
            Long previous = entry.last().get(id);
            stopped |= rule.gapMs() == 0 || previous != null && nowMs - previous < rule.gapMs();
        }
        if (stopped) {
            counts.merge(id, 1L, Long::sum);
            return false;
        }
        for (var entry : exact.values()) {
            if (entry.rule().ids().contains(id) && entry.rule().matches(volume, pitch)) entry.last().put(id, nowMs);
        }
        return true;
    }

    public synchronized Subscription add(Sounds.Level level) {
        Object key = new Object();
        levels.put(key, level);
        adjusting = true;
        return () -> removeLevel(key);
    }

    private synchronized void removeLevel(Object key) {
        levels.remove(key);
        adjusting = !levels.isEmpty();
    }

    public boolean adjusting() { return adjusting; }

    /** For a play whose pitch is not known: only levels for every pitch count. */
    public float gain(String id, float raw) {
        return gain(id, raw, Float.NaN);
    }

    public synchronized float gain(String id, float raw, float pitch) {
        int percent = 100;
        for (var level : levels.values()) {
            if (level.ids().contains(id) && (level.sourceVolume().isEmpty()
                    || level.sourceVolume().getAsDouble() == raw) && (level.pitch().isEmpty()
                    || Math.abs(level.pitch().getAsDouble() - pitch) < Sounds.Level.SAME_PITCH)) percent = Math.min(percent, level.percent());
        }
        return percent / 100f;
    }

    static String normalise(String id) {
        if (id.isBlank()) throw new IllegalArgumentException("Blank sound id");
        String name = id.trim().toLowerCase(Locale.ROOT);
        return name.contains(":") ? name : "minecraft:" + name;
    }

    private static int strictest(int a, int b) {
        return a == 0 || b == 0 ? 0 : Math.max(a, b);
    }

    public synchronized Subscription add(Map<String, Integer> rules) {
        Map<String, Integer> copy = new HashMap<>();
        rules.forEach((id, gap) -> {
            if (gap < 0 || gap > 600_000) throw new IllegalArgumentException("Invalid sound gap " + gap);
            copy.merge(normalise(id), gap, SoundQuietRegistry::strictest);
        });
        Object key = new Object();
        subscriptions.put(key, copy);
        merge(copy);
        return () -> remove(key);
    }

    private void merge(Map<String, Integer> rules) {
        rules.forEach((id, gap) -> gaps.merge(id, gap, SoundQuietRegistry::strictest));
    }

    private synchronized void remove(Object key) {
        if (subscriptions.remove(key) == null) return;
        gaps.clear();
        subscriptions.values().forEach(this::merge);
        last.keySet().retainAll(gaps.keySet());
    }

    /** The platform supplies a fully qualified, lower-case registry id. */
    public synchronized boolean allow(String id, long nowMs) {
        Integer gap = gaps.get(id);
        if (gap == null) return true;
        Long previous = last.get(id);
        if (gap > 0 && (previous == null || nowMs - previous >= gap)) {
            last.put(id, nowMs);
            return true;
        }
        counts.merge(id, 1L, Long::sum);
        return false;
    }

    public synchronized long stopped(Set<String> ids) {
        return ids.stream().map(SoundQuietRegistry::normalise).distinct()
                .mapToLong(id -> counts.getOrDefault(id, 0L)).sum();
    }
}
