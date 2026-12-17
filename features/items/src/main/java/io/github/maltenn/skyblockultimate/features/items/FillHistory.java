package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.features.items.FillModel.Status;
import io.github.maltenn.skyblockultimate.features.items.OrderBook.Tracked;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;

final class FillHistory {
    static String key(Tracked o) {
        return key(o, o.id.isBlank() ? o.product : o.id);
    }

    private static String key(Tracked o, String product) {
        return o.side() + "|" + product + "|" + o.amount
                + "|" + Math.round(o.price * 10) + "|" + o.placedAt;
    }

    record Reading(long filled, long at) {
        Reading {
            if (filled < 0 || at < 0) throw new IllegalArgumentException();
        }
    }

    static final class Entry {
        Reading previous = new Reading(0, 0);
        Reading latest = previous;
        long seenAt, tiedSince;
        Status status = Status.UNKNOWN;
        boolean alerted;

        void read(long filled, long at) {
            if (at <= seenAt) return;
            seenAt = at;
            if (latest.at > 0 && latest.filled == filled) return;
            previous = latest;
            latest = new Reading(filled, at);
        }

        void top(boolean tied, long at) {
            if (!tied) tiedSince = 0;
            else if (tiedSince == 0) tiedSince = at;
        }
    }

    private final LinkedHashMap<String, Entry> entries = new LinkedHashMap<>();

    // The item catalog may become available after the first menu reading.
    void resolved(Tracked order) {
        String key = key(order);
        if (order.id.isBlank() || entries.containsKey(key)) return;
        var byName = entries.remove(key(order, order.product));
        if (byName != null) entries.put(key, byName);
    }

    Entry entry(String key) {
        var entry = entries.computeIfAbsent(key, ignored -> new Entry());
        if (entries.size() > OrderBook.LIMIT) entries.pollFirstEntry();
        return entry;
    }

    OptionalDouble ratePerHour(String key) {
        var e = entries.get(key);
        if (e == null || e.previous.at == 0) return OptionalDouble.empty();
        long elapsed = e.latest.at - e.previous.at;
        long delta = e.latest.filled - e.previous.filled;
        return elapsed >= 300_000 && delta > 0
                ? OptionalDouble.of(delta * (double) OrderBook.HOUR / elapsed) : OptionalDouble.empty();
    }

    void forget(Set<String> keep) { entries.keySet().retainAll(keep); }
    Set<Map.Entry<String, Entry>> all() { return entries.entrySet(); }
}
