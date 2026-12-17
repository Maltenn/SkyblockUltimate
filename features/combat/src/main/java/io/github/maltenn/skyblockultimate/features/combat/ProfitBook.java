package io.github.maltenn.skyblockultimate.features.combat;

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
    private record Receipt(String name, long count, long time, boolean chat) { }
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

        Quest(String key, long start, long full, boolean half) {
            this.key = key;
            this.family = key.substring(0, key.lastIndexOf('_'));
            this.start = start;
            this.full = full;
            this.expected = half ? full / 2 : full;
        }

        Entry add(long count, double amount) {
            profit += amount;
            return new Entry(key, count, amount);
        }

        boolean accepts(String name) {
            return SlayerLoot.counts(family, name, seen);
        }

        // Consume opposite-source quantities once, including partial stacks.
        Entry loot(String name, long count, double each, long now, boolean chat) {
            if (chat) {
                seen.add(name);
            }
            receipts.removeIf(r -> now - r.time > 60_000);
            var it = receipts.listIterator();
            while (it.hasNext() && count > 0) {
                Receipt r = it.next();
                if (r.chat != chat && r.name.equalsIgnoreCase(name)) {
                    long matched = Math.min(count, r.count);
                    count -= matched;
                    if (matched == r.count) {
                        it.remove();
                    } else {
                        it.set(new Receipt(name, r.count - matched, r.time, r.chat));
                    }
                }
            }
            if (count > 0) {
                receipts.add(new Receipt(name, count, now, chat));
            }
            return add(count, count * each);
        }
    }

    private Quest current;
    private final List<Quest> ended = new ArrayList<>();
    private final List<Payment> pending = new ArrayList<>();
    private Long started;
    private Quest lastKill;
    private boolean learnedHalf;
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
        current = new Quest(key, started == null ? now : started, full, half || learn && learnedHalf);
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
        boolean half = ratio >= 0.475 && ratio <= 0.525;
        boolean full = ratio >= 0.95 && ratio <= 1.05;
        if (payment.bank || half || full) {
            current.actual = payment.coins;
            // A bank withdrawal only describes this payment. Learn discounts from purse losses.
            if (!payment.bank && (half || full)) {
                learnedHalf = half;
            }
        }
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
        return q == null ? null : q.loot(name, count, each, now, true);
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
        Quest active = shown ? current : null;
        Quest target = active;
        // An unmatched chat receipt is stronger evidence than a shared token name.
        for (Quest q : ended.reversed()) {
            if (q.receipts.stream().anyMatch(r -> r.chat && now - r.time <= 60_000
                    && r.name.equalsIgnoreCase(name))) {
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
        if (target == null || !all && !target.accepts(name)) {
            return null;
        }
        if (target == current) {
            newLoot = true;
        } else {
            target.inBatch = true;
        }
        return target.loot(name, count, each, now, false);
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
