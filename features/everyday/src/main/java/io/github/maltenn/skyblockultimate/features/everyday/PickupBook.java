package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;

/** A visible row may expire before the server reports the corresponding sack transfer. */
final class PickupBook {
    static final long WARMUP_MS = 3000, REBOUND_MS = 10_000, SACK_MS = 35_000;
    private static final int MAX_PENDING = 256, MAX_KEYS = 4096;
    /**
     * {@code COMPACTED}: what a sack's own compaction removed (#506), counted in the totals but
     * never shown as a row and never matched against inventory moves. {@code COINS}: from the purse.
     */
    enum Source { INVENTORY, SACK, SHIFT, COMPACTED, COINS }
    record Change(String key, String id, String name, long delta, Source source, double price) {}
    record Result(long remaining, long gainedDelta, double valueDelta) {}
    record Row(String id, String name, long amount, double value, boolean sack, double perMinute) {}
    private record Sign(String key, boolean gain) {}

    private static final class Visible {
        final Change item;
        long amount, last;
        double value;
        boolean sack;

        Visible(Change item) {
            this.item = item;
        }
    }

    private static final class Pending {
        final long time;
        final Change change;
        final Visible row;
        long amount;

        Pending(long time, Change change, Visible row, long amount) {
            this.time = time;
            this.change = change;
            this.row = row;
            this.amount = amount;
        }
    }

    // Only recent inventory gains are reversible. Fold older samples into fixed endpoints.
    private static final class Stats {
        long gained, lost, samples, first, last;
        double value;

        void sample(long time) {
            if (samples++ == 0 || time < first) first = time;
            last = Math.max(last, time);
        }

        void add(long amount, boolean gain, double coins) {
            if (gain) gained += amount;
            else lost -= amount;
            value += coins;
        }
    }

    private final ArrayDeque<Pending> pending = new ArrayDeque<>();
    private final LinkedHashMap<Sign, Visible> visible = new LinkedHashMap<>();
    private final LinkedHashMap<String, Stats> totals = new LinkedHashMap<>();
    private long ready;

    PickupBook(long now) {
        travel(now);
    }

    void travel(long now) {
        while (!pending.isEmpty()) settle();
        visible.clear();
        ready = now + WARMUP_MS;
    }

    private void settle() {
        Pending p = pending.removeFirst();
        Stats stats = totals.get(p.change.key());
        if (stats != null && p.row != null && p.amount > 0) stats.sample(p.time);
    }

    private void prune(long now, long lifetime) {
        while (!pending.isEmpty() && now - pending.getFirst().time > SACK_MS) settle();
        visible.values().removeIf(row -> now - row.last >= lifetime);
    }

    Result accept(long now, Change c, long lifetime, Set<String> ignore) {
        return accept(now, c, lifetime, ignore, true);
    }

    /** Match transfers even outside a tracked place. Uncredited changes can still cancel later moves. */
    Result accept(long now, Change c, long lifetime, Set<String> ignore, boolean credit) {
        prune(now, lifetime);
        if (now < ready || ignore.contains(c.id()) || c.delta() == 0) return new Result(0, 0, 0);
        long left = c.delta();
        if (c.source() == Source.SHIFT) {
            remember(new Pending(now, c, null, left));
            return new Result(0, 0, 0);
        }

        if (c.source() == Source.COMPACTED) {
            double value = left * c.price();
            stats(c.key()).add(left, left > 0, value);
            return new Result(0, 0, value);
        }

        long gained = 0;
        double coins = 0;
        var it = pending.iterator();
        while (left != 0 && it.hasNext()) {
            Pending p = it.next();
            if (!p.change.key().equals(c.key()) || (left > 0) == (p.amount > 0)) continue;
            if (c.source() == Source.INVENTORY && (p.change.source() == Source.SHIFT || now - p.time > REBOUND_MS)) continue;
            long undo = left > 0 ? Math.min(left, -p.amount) : Math.max(left, -p.amount);
            if (p.row != null) {
                double correction = undo * p.change.price();
                coins += correction;
                if (p.amount > 0) gained += undo;
                totals.get(c.key()).add(undo, p.amount > 0, correction);
                p.row.amount += undo;
                p.row.value += correction;
                Sign sign = new Sign(c.key(), p.amount > 0);
                if (visible.remove(sign, p.row) && p.row.amount != 0) {
                    p.row.last = now;
                    visible.put(sign, p.row);
                }
            }
            left -= undo;
            p.amount += undo;
            if (p.amount == 0) it.remove();
        }
        if (!credit) {
            if (left != 0 && c.source() == Source.INVENTORY) remember(new Pending(now, c, null, left));
            return new Result(0, gained, coins);
        }
        if (left != 0) {
            Stats stats = stats(c.key());
            double value = left * c.price();
            stats.add(left, left > 0, value);
            Sign sign = new Sign(c.key(), left > 0);
            Visible row = visible.remove(sign);
            if (row == null) row = new Visible(c);
            row.amount += left;
            row.value += value;
            row.last = now;
            // Shards sit in the Hunting Box, not in a sack.
            row.sack |= c.source() == Source.SACK && !c.key().startsWith("SHARD_");
            visible.put(sign, row);
            if (visible.size() > MAX_KEYS) visible.pollFirstEntry();
            if (c.source() == Source.INVENTORY) remember(new Pending(now, c, row, left));
            else if (left > 0) stats.sample(now);
            gained += Math.max(left, 0);
            coins += value;
        }
        return new Result(left, gained, coins);
    }

    private Stats stats(String key) {
        if (!totals.containsKey(key) && totals.size() >= MAX_KEYS) {
            String oldest = totals.pollFirstEntry().getKey();
            pending.removeIf(p -> p.change.key().equals(oldest));
        }
        return totals.computeIfAbsent(key, ignored -> new Stats());
    }

    private void remember(Pending p) {
        if (pending.size() >= MAX_PENDING) settle();
        pending.addLast(p);
    }

    int pendingCount() {
        return pending.size();
    }

    private double rate(String key) {
        Stats stats = totals.get(key);
        if (stats == null) return 0;
        long n = stats.samples, first = stats.first, last = stats.last;
        for (Pending p : pending) {
            if (p.row == null || p.amount <= 0 || !key.equals(p.change.key())) continue;
            if (n++ == 0 || p.time < first) first = p.time;
            last = Math.max(last, p.time);
        }
        long span = last - first;
        return span > 0 && (span >= 60_000 || n >= 3) ? stats.gained * 60_000.0 / span : 0;
    }

    List<Row> rows(long now, long lifetime, int limit, boolean removed, long minimum) {
        prune(now, lifetime);
        List<Row> rows = new ArrayList<>();
        for (Visible row : visible.reversed().values()) {
            if ((!removed && row.amount < 0) || Math.abs(row.value) < minimum) continue;
            rows.add(new Row(row.item.id(), row.item.name(), row.amount, row.value, row.sack,
                    row.amount > 0 ? rate(row.item.key()) : 0));
            if (rows.size() == limit) break;
        }
        return List.copyOf(rows);
    }
}
