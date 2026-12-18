package io.github.maltenn.skyblockultimate.features.combat;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

final class PaceBook {
    private record Gain(long from, long at, long count) {}
    private static final class Window {
        final ArrayDeque<Gain> gains = new ArrayDeque<>();
        long at, session;
        long kills = -1;
    }

    private final Map<String, Window> windows = new HashMap<>();
    private String focus;
    private long latest;

    boolean read(String key, long kills, long now) {
        var w = windows.computeIfAbsent(key, ignored -> new Window());
        long gap = now - w.at;
        if (gap < 0 || gap > 90_000) w.gains.clear();
        boolean gained = gap >= 0 && gap <= 60_000 && w.kills >= 0 && kills > w.kills;
        if (gained) {
            long count = kills - w.kills;
            w.gains.add(new Gain(w.at, now, count));
            w.session += count;
            focus = key;
            latest = now;
        }
        w.kills = kills;
        w.at = now;
        trim(w, now);
        return gained;
    }

    private static void trim(Window w, long now) {
        while (!w.gains.isEmpty() && now - w.gains.getFirst().at >= 300_000) w.gains.removeFirst();
    }

    OptionalDouble perHour(String key, long now) {
        var w = windows.get(key);
        if (w == null || now < w.at || now - w.at > 90_000) return OptionalDouble.empty();
        trim(w, now);
        if (w.gains.isEmpty()) return OptionalDouble.empty();
        long duration = Math.min(300_000, now - w.gains.getFirst().from);
        long count = w.gains.stream().mapToLong(Gain::count).sum();
        return duration >= 30_000 && count >= 3 ? OptionalDouble.of(count * 3_600_000d / duration)
                : OptionalDouble.empty();
    }

    long session(String key) {
        return windows.containsKey(key) ? windows.get(key).session : 0;
    }

    Optional<String> focus(long now) {
        return now >= latest && now - latest < 60_000 ? Optional.ofNullable(focus) : Optional.empty();
    }

    void missing() {
        focus = null;
        windows.values().forEach(w -> w.kills = -1);
    }
}
