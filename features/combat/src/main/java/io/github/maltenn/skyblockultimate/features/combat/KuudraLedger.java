package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.*;

final class KuudraLedger {
    record Stats(long runs, long total, long best) {}
    private final Map<KeyTier, Stats> tiers = new EnumMap<>(KeyTier.class);
    private long first;
    long runs, session, last;

    Stats stats(KeyTier tier) { return tiers.get(tier); }

    long total() {
        long sum = 0;
        for (var stats : tiers.values()) sum += stats.total;
        return sum;
    }

    boolean empty() { return tiers.isEmpty(); }

    void claim(KeyTier tier, long profit, long now) {
        var old = tiers.get(tier);
        tiers.put(tier, old == null ? new Stats(1, profit, profit)
                : new Stats(old.runs + 1, old.total + profit, Math.max(old.best, profit)));
        if (runs++ == 0) first = now;
        session += profit;
        last = profit;
    }

    Long perHour(long now) {
        long elapsed = now - first;
        if (runs == 0 || elapsed <= 0 || runs < 2 && elapsed < 600) return null;
        return Math.round(session * 3600.0 / elapsed);
    }

    // A scoped feature can be constructed again on returning from the Hub.
    void save(Tracker tracker) {
        tracker.setLabel("ledger", encode());
        tracker.add("runs", 1);
        tracker.add("profit", last);
        if (runs == 1) tracker.add("first", first);
        tracker.setLabel("last", Long.toString(last));
    }

    static KuudraLedger load(Tracker tracker) {
        var ledger = decode(tracker.label("ledger").orElse(""));
        if (!ledger.empty() && tracker.session("runs") > 0) {
            ledger.runs = (long) tracker.session("runs");
            ledger.session = (long) tracker.session("profit");
            ledger.first = (long) tracker.session("first");
            try {
                ledger.last = Long.parseLong(tracker.label("last").orElse(""));
            } catch (NumberFormatException invalid) {
                return new KuudraLedger();
            }
        }
        return ledger;
    }

    String encode() {
        var lines = new StringJoiner("\n").add("v1");
        tiers.forEach((tier, s) -> lines.add(tier.name()).add(Long.toString(s.runs))
                .add(Long.toString(s.total)).add(Long.toString(s.best)));
        return lines.toString();
    }

    static KuudraLedger decode(String text) {
        var ledger = new KuudraLedger();
        if (text == null) return ledger;
        try {
            var lines = text.lines().iterator();
            if (!lines.next().equals("v1")) return ledger;
            while (lines.hasNext()) {
                var tier = KeyTier.valueOf(lines.next());
                var stats = new Stats(Long.parseLong(lines.next()), Long.parseLong(lines.next()),
                        Long.parseLong(lines.next()));
                if (stats.runs <= 0 || ledger.tiers.put(tier, stats) != null) return new KuudraLedger();
            }
            return ledger;
        } catch (IllegalArgumentException | NoSuchElementException invalid) {
            return new KuudraLedger();
        }
    }
}
