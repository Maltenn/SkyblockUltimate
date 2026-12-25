package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.features.items.WatchList.Watch;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** One account per concrete item, even when several items match a single wildcard. */
final class WatchBook {
    record Options(long cooldownSeconds, long minGain, long windowMinutes) {}
    record Gain(String name, String id, long delta, long stored, String prefix) {
        boolean certain() { return stored >= 0 && prefix.isEmpty(); }

        String key() {
            return id.isEmpty() ? ":" + name.toLowerCase(Locale.ROOT) : id.toUpperCase(Locale.ROOT);
        }

        Gain combine(Gain other) {
            return new Gain(name, id, delta + other.delta, other.stored, other.prefix);
        }
    }
    record Change(Gain item, long session, long step, long goal) {}
    record Notice(Gain item, long session, long plain, boolean held, long multiple, long goal,
                  long rate, long floor) {}
    record Outcome(List<Change> gains, List<Notice> notices, boolean uncertain) {}
    record Status(long session, double rate) {}
    private record Sample(long time, long delta) {}

    private static final class Account {
        Watch watch;
        Gain item;
        long session, held, lastAlert = -1;
        final ArrayDeque<Sample> history = new ArrayDeque<>();
        boolean armed;
        double rate;

        void clearRate() {
            history.clear();
            armed = false;
            rate = 0;
        }

        long measure(long now, long minutes) {
            while (!history.isEmpty() && now - history.getFirst().time > 3_600_000) history.removeFirst();
            long first = now;
            double sum = 0;
            for (var sample : history.reversed()) {
                if (now - sample.time > minutes * 60_000) break;
                first = sample.time;
                sum += sample.delta;
            }
            if (sum == 0) {
                rate = 0;
                return Long.MAX_VALUE;
            }
            long span = history.getLast().time - first;
            rate = span < 60_000 ? Double.NaN : sum * 3_600_000 / span;
            return first + minutes * 60_000 + 1;
        }
    }

    private final Map<String, Account> accounts = new LinkedHashMap<>();
    private WatchList list = WatchList.parse("");
    private Options options;
    private boolean active = true;
    private long nextExpiry = Long.MAX_VALUE;

    void configure(WatchList next, Options settings) {
        list = next;
        options = settings;
        nextExpiry = 0;
        accounts.values().removeIf(a -> {
            Watch watch = next.resolve(a.item.id, a.item.name);
            if (watch == null || !watch.query().equalsIgnoreCase(a.watch.query())) return true;
            if (watch.quiet()) a.held = 0;
            if (!watch.floorPerHour().equals(a.watch.floorPerHour())) a.armed = false;
            a.watch = watch;
            return false;
        });
    }

    void reset() {
        accounts.clear();
        nextExpiry = Long.MAX_VALUE;
    }

    void islandChanged() {
        accounts.values().forEach(Account::clearRate);
        nextExpiry = Long.MAX_VALUE;
    }

    void active(boolean present) {
        active = present;
    }

    // All rows carry the final mirror reading. Net them before counting any positive movement.
    Outcome onSummary(List<Gain> rows, long now, Options settings, boolean uncertain) {
        return onSummary(rows, now, settings, uncertain, new HandInserts());
    }

    /** What the player put in counts towards the stored total, not as a gain. */
    Outcome onSummary(List<Gain> rows, long now, Options settings, boolean uncertain, HandInserts hand) {
        options = settings;
        var changes = new ArrayList<Change>();
        var notices = new ArrayList<Notice>();
        Map<String, Gain> net = new LinkedHashMap<>();
        for (var row : rows) net.merge(row.key(), row, Gain::combine);
        for (var item : net.values()) {
            Watch watch = list.resolve(item.id, item.name);
            if (watch == null) continue;
            String key = item.key();
            Account account = accounts.get(key);
            if (account == null && !item.id.isEmpty()) {
                account = accounts.remove(":" + item.name.toLowerCase(Locale.ROOT));
            }
            if (account == null && item.delta <= 0) continue;
            if (account == null || !account.watch.equals(watch)) {
                account = new Account();
                account.watch = watch;
            }
            accounts.put(key, account);
            account.item = item;
        }
        for (var a : accounts.values()) {
            long stored = Math.max(0, a.item.delta);
            long delta = stored - (stored > 0 ? hand.take(a.item.id, stored, now) : 0);
            Gain item = stored == delta ? a.item
                    : new Gain(a.item.name, a.item.id, delta, a.item.stored, a.item.prefix);
            long multiple = 0, goal = 0;
            boolean held = a.held > 0;
            if (stored > 0) {
                long previous = a.session;
                a.session += delta;
                if (active && delta > 0) a.history.addLast(new Sample(now, delta));
                if (!a.watch.quiet()) a.held += delta;
                // Derive both edges from the previous totals, including menu corrections.
                long step = a.watch.every().orElse(0);
                if (step > 0 && a.session / step > previous / step) multiple = a.session / step * step;
                long target = a.watch.total().orElse(0);
                if (target > 0 && item.stored >= target && item.stored - stored < target) goal = target;
                changes.add(new Change(item, a.session, multiple > 0 ? step : 0, goal));
            }
            long plain = 0;
            if (a.held >= settings.minGain && (a.lastAlert < 0 || now - a.lastAlert >= settings.cooldownSeconds * 1000)) {
                plain = a.held;
                a.held = 0;
                a.lastAlert = now;
            }
            if (plain > 0 || multiple > 0 || goal > 0) {
                notices.add(new Notice(item, a.session, plain, held, multiple, goal, 0, 0));
            }
            if (a.item.delta != 0) a.item = new Gain(item.name, item.id, 0, item.stored, item.prefix);
        }
        notices.addAll(tick(now));
        return new Outcome(changes, notices, uncertain);
    }

    boolean due(long now) {
        return active && now >= nextExpiry;
    }

    List<Notice> tick(long now) {
        if (!active) return List.of();
        nextExpiry = Long.MAX_VALUE;
        var stalls = new ArrayList<Notice>();
        for (var a : accounts.values()) {
            nextExpiry = Math.min(nextExpiry, a.measure(now, options.windowMinutes));
            if (a.watch.floorPerHour().isEmpty() || Double.isNaN(a.rate)) continue;
            long floor = a.watch.floorPerHour().getAsLong();
            if (a.rate >= floor) a.armed = true;
            else if (a.armed) {
                a.armed = false;
                stalls.add(new Notice(a.item, a.session, 0, false, 0, 0, (long) a.rate, floor));
            }
        }
        return stalls;
    }

    Status status(Watch watch) {
        long session = 0;
        double rate = 0;
        for (var a : accounts.values()) {
            if (!a.watch.equals(watch)) continue;
            session += a.session;
            rate += a.rate;
        }
        return new Status(session, rate);
    }
}
