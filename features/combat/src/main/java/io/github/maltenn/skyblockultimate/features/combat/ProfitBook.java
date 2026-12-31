package io.github.maltenn.skyblockultimate.features.combat;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Only unfinished quests live here. Session and profile accounting belongs to the tracker. */
final class ProfitBook {
    record Entry(String key, long count, double amount) {
        String family() { return key.substring(0, key.lastIndexOf('_')); }
        int tier() { return Integer.parseInt(key.substring(key.lastIndexOf('_') + 1)); }
    }

    record Result(Entry net, long fee, long seconds) { }
    /** Who tells about loot. One drop can be told by all three, seconds apart and in any order. */
    enum Source { CHAT, SACK, INVENTORY }

    /** Loot that was counted once, and who has told about it so far. */
    private record Receipt(String name, long count, long time, double each, Set<Source> told) {
        Receipt with(long amount) { return new Receipt(name, amount, time, each, told); }

        Receipt and(long amount, Source source) {
            var all = EnumSet.copyOf(told);
            all.add(source);
            return new Receipt(name, amount, time, each, all);
        }
    }

    private static final long REMEMBERED = 60_000;
    /** Short, as a compactor takes items away too, and what follows then is new. */
    private static final long THROWN = 15_000;
    /** Three Slayers at level VII take off 4%, the Bartender's Brewery project 5%, both together 8.8%. */
    private static final double[] PRICES = {0.912, 0.95, 0.96, 1};
    private record Payment(long coins, boolean bank) { }

    private static final class Quest {
        final String key;
        final String family;
        final long start;
        final long full;
        final long expected;
        final Set<String> seen = new HashSet<>();
        final List<Receipt> receipts = new ArrayList<>();
        long actual;
        long fee;
        long end;
        boolean received;
        boolean inBatch;
        double profit;

        Quest(String key, long start, long full, double price) {
            this.key = key;
            this.family = key.substring(0, key.lastIndexOf('_'));
            this.start = start;
            this.full = full;
            this.expected = Math.round(full * price);
        }

        Entry add(long count, double amount) {
            profit += amount;
            return new Entry(key, count, amount);
        }

        boolean accepts(String name) {
            return SlayerLoot.counts(family, name, seen);
        }

        // What another source already told counts once, including partial stacks.
        Entry loot(String name, long count, double each, long now, Source source) {
            if (source == Source.CHAT) {
                seen.add(name);
            }
            receipts.removeIf(r -> now - r.time > REMEMBERED);
            var it = receipts.listIterator();
            while (it.hasNext() && count > 0) {
                Receipt r = it.next();
                if (r.told.contains(source) || !r.name.equalsIgnoreCase(name)) continue;
                long matched = Math.min(count, r.count);
                count -= matched;
                it.set(r.and(matched, source));
                if (matched < r.count) it.add(r.with(r.count - matched));
            }
            if (count > 0) {
                receipts.add(new Receipt(name, count, now, each, EnumSet.of(source)));
            }
            return add(count, count * each);
        }

        /** Takes back what only the inventory told, or null when there is nothing of it. */
        Entry back(String name, long count, long now) {
            long taken = 0;
            double amount = 0;
            var it = receipts.listIterator();
            while (it.hasNext() && taken < count) {
                Receipt r = it.next();
                if (now - r.time > REMEMBERED || !r.name.equalsIgnoreCase(name)
                        || !r.told.equals(EnumSet.of(Source.INVENTORY))) continue;
                long part = Math.min(count - taken, r.count);
                taken += part;
                amount += part * r.each;
                if (part == r.count) it.remove();
                else it.set(r.with(r.count - part));
            }
            return taken == 0 ? null : add(-taken, -amount);
        }
    }

    private record Dropped(long count, long time) {
        long within(long now) { return now - time > THROWN ? 0 : count; }
    }

    private final Map<String, Dropped> dropped = new HashMap<>();
    private Quest current;
    private final List<Quest> ended = new ArrayList<>();
    private final List<Payment> pending = new ArrayList<>();
    private Long started;
    private Quest lastKill;
    /** The part of the full price the last quests cost, half price included. */
    private double learned = 1;
    private boolean newLoot;

    void questStarted(long now) {
        current = null;
        started = now;
        pending.clear();
    }

    void questStarted(String key, long now, long full, boolean half, boolean learn) {
        questStarted(now);
        shown(key, now, full, half, learn);
    }

    /** A sidebar may first identify the quest after payment, or midway through a fight. */
    void shown(String key, long now, long full, boolean half, boolean learn) {
        if (current != null && current.key.equals(key)) {
            return;
        }
        double price = learn ? learned : 1;
        if (half && price > 0.6) price /= 2;
        current = new Quest(key, started == null ? now : started, full, price);
        if (learn) {
            pending.forEach(this::apply);
        }
        pending.clear();
    }

    void fee(long coins, boolean bank, long now) {
        if (started == null || now - started > 5_000 || coins <= 0) {
            return;
        }
        Payment candidate = new Payment(coins, bank);
        if (current == null) {
            pending.add(candidate);
        } else {
            apply(candidate);
        }
    }

    private void apply(Payment payment) {
        if (current.actual != 0 || current.full == 0) {
            return;
        }
        double ratio = (double) payment.coins / current.full;
        boolean half = ratio >= 0.45 && ratio <= 0.525;
        boolean full = ratio >= 0.9 && ratio <= 1.05;
        if (payment.bank || half || full) {
            current.actual = payment.coins;
            // A bank withdrawal only describes this payment. Learn discounts from purse losses.
            if (!payment.bank && (half || full)) {
                learned = half ? price(ratio * 2) / 2 : price(ratio);
            }
        }
    }

    /** Coins of a mob can come in the same moment, so what left the purse is the price or a little less. */
    private static double price(double paid) {
        for (double price : PRICES) if (paid <= price + 0.001) return price;
        return 1;
    }

    boolean canCountMob(long now) {
        return current != null && (lastKill == null || now - lastKill.end > 2_000);
    }

    Entry mob(long coins) {
        return current.add(1, coins);
    }

    Entry questEnded(boolean slain, long now, boolean learn) {
        if (current == null) {
            return null;
        }
        Quest q = current;
        current = null;
        started = null;
        q.end = now;
        if (slain) {
            lastKill = q;
        }
        q.fee = learn && q.actual > 0 ? q.actual : q.expected;
        ended.add(q);
        return q.add(slain ? 1 : 0, -q.fee);
    }

    Entry chatDrop(String name, long count, double each, long now, boolean shown) {
        Quest q = shown ? current : null;
        if (q == null && lastKill != null && now - lastKill.end <= SlayerProfit.AFTER_KILL.toMillis()) {
            q = lastKill;
        }
        return q == null ? null : q.loot(name, count, each, now, Source.CHAT);
    }

    boolean awaitingLoot() {
        return !ended.isEmpty();
    }

    // A delayed token stack belongs to the completed fight even after auto-start.
    // For ambiguous repeats, give the first batch to the previous kill.
    Entry sackRow(String name, long count, double each, long now, boolean shown, boolean all) {
        if (count <= 0) {
            return null;
        }
        Quest target = target(name, now, shown, Source.SACK);
        if (target == null || !all && !target.accepts(name)) {
            return null;
        }
        if (target == current) {
            newLoot = true;
        } else {
            target.inBatch = true;
        }
        return target.loot(name, count, each, now, Source.SACK);
    }

    private Quest target(String name, long now, boolean shown, Source source) {
        Quest active = shown ? current : null;
        Quest target = active;
        // An unmatched chat receipt is stronger evidence than a shared token name.
        for (Quest q : ended.reversed()) {
            if (q.receipts.stream().anyMatch(r -> r.told.contains(Source.CHAT) && !r.told.contains(source)
                    && now - r.time <= REMEMBERED && r.name.equalsIgnoreCase(name))) {
                target = q;
                break;
            }
            if (q.accepts(name) && (active == null || !active.accepts(name)
                    || !q.received && !active.seen.contains(name))) {
                target = q;
                break;
            }
        }
        if (target == null && !ended.isEmpty()) {
            target = ended.getLast();
        }
        return target;
    }

    /** Loot that came into the inventory: all there is without a sack for it. */
    Entry pickedUp(String name, long count, double each, long now, boolean shown) {
        long again = Math.min(count, dropped.getOrDefault(name, new Dropped(0, 0)).within(now));
        if (again > 0) dropped.computeIfPresent(name, (key, old) -> new Dropped(old.count - again, old.time));
        if (count <= again) return null;
        Quest target = target(name, now, shown, Source.INVENTORY);
        return target == null || !target.accepts(name) ? null
                : target.loot(name, count - again, each, now, Source.INVENTORY);
    }

    /** It left the inventory: thrown on the ground it can come back, and is no new loot then. */
    void left(String name, long count, long now) {
        dropped.values().removeIf(old -> old.within(now) == 0);
        dropped.merge(name, new Dropped(count, now), (old, more) -> new Dropped(old.count + more.count, now));
    }

    /** A sack gave this out, so what the inventory just got was no loot. One entry per quest that had counted it. */
    List<Entry> fromSack(String name, long count, long now) {
        var entries = new ArrayList<Entry>();
        var quests = new ArrayList<>(ended);
        if (current != null) quests.add(current);
        for (Quest quest : quests.reversed()) {
            Entry entry = count > 0 ? quest.back(name, count, now) : null;
            if (entry == null) continue;
            entries.add(entry);
            count += entry.count;
        }
        return entries;
    }

    List<Result> close(long now, long window, boolean batchFinished) {
        List<Result> results = new ArrayList<>();
        ended.removeIf(q -> {
            if (now - q.end >= window || batchFinished && newLoot) {
                results.add(new Result(new Entry(q.key, 1, q.profit), q.fee, (q.end - q.start) / 1000));
                return true;
            }
            if (batchFinished && q.inBatch) {
                q.inBatch = false;
                q.received = true;
            }
            return false;
        });
        if (batchFinished) {
            newLoot = false;
        }
        return results;
    }
}
