package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class RareCropBook {
    record Gap(long millis, long breaks) {}
    record Drop(long session, Long total, Gap previous) {}
    record Row(String name, long session, Long total, Gap since, Long best, long average) {}
    record Panel(List<Row> crops, List<Row> tiers, String last) {}

    private static final Comparator<Row> ORDER = Comparator.comparingLong(Row::session).reversed()
            .thenComparing(Row::total, Comparator.nullsLast(Comparator.reverseOrder())).thenComparing(Row::name);

    private final Tracker tracker;
    private final boolean known;
    // The service remains on the previous profile until another ID arrives.
    private final Map<String, Long> anonymous = new HashMap<>();
    // The tracker enumerates session keys only. Index the saved keys for relogs and resets.
    private final Map<String, Stamp> stamps = new HashMap<>();
    private record Stamp(long time, long breaks, Long best) {}
    private String last;

    RareCropBook(Tracker tracker, boolean known) {
        this.tracker = tracker;
        this.known = known;
        if (!known) return;
        last = tracker.label("last").orElse(null);
        tracker.label("keys").ifPresent(keys -> {
            for (String key : keys.split("\n")) {
                Long time = read("time." + key);
                Long breaks = read("breaks." + key);
                if (time != null && breaks != null) stamps.put(key, new Stamp(time, breaks, read("best." + key)));
            }
        });
    }

    private Long read(String label) {
        try {
            return tracker.label(label).map(Long::valueOf).orElse(null);
        } catch (NumberFormatException invalid) {
            return null;
        }
    }

    private void add(String key, long amount) {
        if (known) tracker.add(key, amount);
        else anonymous.merge(key, amount, Long::sum);
    }

    void broke() { add("breaks", 1); }
    long session(String key) { return known ? (long) tracker.session(key) : anonymous.getOrDefault(key, 0L); }
    Long total(String key) { return known ? (long) tracker.total(key) : null; }
    private long count(String key) { return known ? total(key) : session(key); }
    String last() { return last; }

    Gap since(long now) { return gap(stamps.get("crop." + last), now); }

    private Gap gap(Stamp stamp, long now) {
        return stamp == null ? null : new Gap(Math.max(0, now - stamp.time), count("breaks") - stamp.breaks);
    }

    Drop crop(String name, long now) {
        add("crops", 1);
        last = name;
        if (known) tracker.setLabel("last", name);
        return record("crop." + name, now);
    }

    Drop tier(String name, long amount, long now) {
        add("tiers", 1);
        add("tier_items." + name, amount);
        return record("tier." + name, now);
    }

    private Drop record(String key, long now) {
        add(key, 1);
        Stamp old = stamps.get(key);
        Gap previous = gap(old, now);
        Long best = previous == null ? null : Math.max(old.best == null ? 0 : old.best, previous.breaks);
        Stamp stamp = new Stamp(now, count("breaks"), best);
        stamps.put(key, stamp);
        if (known) {
            if (old == null) tracker.setLabel("keys", String.join("\n", stamps.keySet()));
            tracker.setLabel("time." + key, Long.toString(now));
            tracker.setLabel("breaks." + key, Long.toString(stamp.breaks));
            if (best != null) tracker.setLabel("best." + key, best.toString());
        }
        return new Drop(session(key), total(key), previous);
    }

    void reset() {
        if (known) tracker.resetSession();
        else {
            anonymous.clear();
            stamps.clear();
            last = null;
        }
    }

    Panel panel(long now, int limit, boolean tiers, boolean always) {
        if (!always && stamps.values().stream().noneMatch(s -> now - s.time < 60_000)) return null;
        return new Panel(rows("crop.", now, limit), tiers ? rows("tier.", now, 4) : List.of(), last);
    }

    private List<Row> rows(String prefix, long now, int limit) {
        return stamps.keySet().stream().filter(key -> key.startsWith(prefix)).map(key -> {
            Stamp stamp = stamps.get(key);
            return new Row(key.substring(prefix.length()), session(key), total(key), gap(stamp, now),
                    stamp.best, count("breaks") / Math.max(1, count(key)));
        }).sorted(ORDER).limit(limit).toList();
    }
}
