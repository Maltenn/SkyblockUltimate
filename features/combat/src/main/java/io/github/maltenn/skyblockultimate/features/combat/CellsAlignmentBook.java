package io.github.maltenn.skyblockultimate.features.combat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

final class CellsAlignmentBook {
    private static final String SELF = ""; // Cannot collide with a player name.
    private final LinkedHashMap<String, Cast> casts = new LinkedHashMap<>();
    private long lastTime = Long.MIN_VALUE;
    private boolean armed;
    private long latestStart = Long.MIN_VALUE;

    private record Cast(String name, long start, boolean aligns, long others, Long ready) {}
    record Row(String name, long tenths, long readySeconds, boolean estimate) {}
    record State(List<Row> rows, long left, String by, long others, boolean warning) {
        long tenths() { return (left + 99) / 100; }
    }

    void clear() {
        casts.clear();
        lastTime = Long.MIN_VALUE;
        armed = false;
        latestStart = Long.MIN_VALUE;
    }

    boolean empty() { return casts.isEmpty(); }

    private long time(long now) {
        lastTime = Math.max(lastTime, now);
        return lastTime;
    }

    void received(String name, long now) {
        put(name.toLowerCase(Locale.ROOT), new Cast(name, time(now), true, -1, null));
    }

    // A negative count denotes the "yourself" line. Keep the first timestamp of a pair.
    void own(long count, long now) {
        long start = time(now);
        Cast prior = casts.get(SELF);
        boolean self = count < 0;
        if (prior != null && start - prior.start <= 500
                && (self ? !prior.aligns : prior.others < 0)) {
            casts.put(SELF, new Cast("You", prior.start, true, self ? prior.others : count, prior.ready));
        } else {
            put(SELF, new Cast("You", start, self, count, null));
        }
    }

    private void put(String key, Cast cast) {
        casts.putLast(key, cast);
        if (casts.size() > 10) casts.pollFirstEntry();
    }

    void cooldown(long ready) {
        // Retain the deadline even after the shared tracker drops its expired entry.
        Cast own = casts.get(SELF);
        if (own != null && ready > own.start) {
            casts.put(SELF, new Cast(own.name, own.start, own.aligns, own.others, ready));
        }
    }

    State read(long now, long duration, long cooldown, long threshold) {
        boolean backwards = now < lastTime;
        long current = time(now);
        var rows = new ArrayList<Row>();
        long left = 0;
        long sourceStart = Long.MIN_VALUE;
        String by = "";
        var iterator = casts.values().iterator();
        while (iterator.hasNext()) {
            Cast cast = iterator.next();
            long remaining = cast.aligns ? Math.max(0, cast.start + duration - current) : 0;
            long ready = (cast.ready == null ? cast.start + cooldown : cast.ready) - current;
            if (remaining == 0 && ready <= 0) {
                iterator.remove();
                continue;
            }
            if (remaining > 0 && remaining >= left) {
                left = remaining;
                by = cast.name;
                sourceStart = cast.start;
            }
            rows.add(new Row(cast.name, (remaining + 99) / 100, Math.max(0, (ready + 999) / 1000),
                    cast.ready == null));
        }
        // Soonest available first, then active rows in expiry order.
        rows.sort(Comparator.comparingLong(Row::tenths).thenComparingLong(Row::readySeconds));
        Cast own = casts.get(SELF);
        // Only a later cast can rearm a warning, even if settings change mid-effect.
        if (sourceStart > latestStart) {
            latestStart = sourceStart;
            armed = left > threshold;
        }
        boolean warning = armed && left > 0 && left <= threshold && !backwards;
        if (left <= threshold) armed = false;
        return new State(List.copyOf(rows), left, by, own == null ? -1 : Math.max(0, own.others), warning);
    }
}
