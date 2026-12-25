package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.features.mining.Gem.Type;
import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.Map;

/** One visit. All quantities except pending Pristine are rough equivalents. Times are milliseconds. */
final class GemLedger {
    private static final long MATCH = 60_000;

    private static final class Batch {
        final Type type;
        final long at;
        long units;

        Batch(Type type, long at, long units) {
            this.type = type;
            this.at = at;
            this.units = units;
        }
    }

    // Inventory credits share batches with the live window so a reversal edits the original gain.
    private final ArrayDeque<Batch> credits = new ArrayDeque<>();
    private final ArrayDeque<Batch> withdrawals = new ArrayDeque<>();
    private final ArrayDeque<Batch> deposits = new ArrayDeque<>();
    /** Gems a chest, corpse, dig or Nucleus bundle named in chat and that have not shown up yet. */
    private final ArrayDeque<Batch> gifts = new ArrayDeque<>();
    /** Came out of a menu and was never counted: a later sack withdrawal of it has nothing to take back. */
    private final ArrayDeque<Batch> moved = new ArrayDeque<>();
    /** Taken back by a sack line that may come before the gems do: they are given back when they arrive. */
    private final ArrayDeque<Batch> reversed = new ArrayDeque<>();
    private final ArrayDeque<Batch> pending = new ArrayDeque<>();
    private final ArrayDeque<Batch> window = new ArrayDeque<>();
    private Map<Type, Long> previous;
    private Map<Type, Long> previousFlawed = Map.of();
    private long guard = 15000, span = 60000, pause = 30000;
    private Long signal, activity;
    private long matched;
    private boolean held;

    void configure(long guardSeconds, long liveSeconds, long pauseSeconds) {
        guard = guardSeconds * 1000;
        span = liveSeconds * 1000;
        pause = pauseSeconds * 1000;
    }

    void tool(boolean equipped, long now) {
        if (held || equipped) signal = now;
        held = equipped;
    }

    void mining(long now) {
        signal = activity = now;
    }

    boolean gate(long now) {
        return guard == 0 || held || signal != null && now - signal <= guard + 30000;
    }

    boolean paused(long now) {
        return activity == null || now - activity > pause;
    }

    Map<Type, Double> live(long now) {
        var rates = new EnumMap<Type, Double>(Type.class);
        while (!window.isEmpty() && now - window.getFirst().at >= span) window.removeFirst();
        if (!paused(now)) {
            for (Batch gain : window) rates.merge(gain.type, gain.units * 3600000.0 / span, Double::sum);
        }
        return rates;
    }

    void pristine(Type type, long flawed, long now) {
        mining(now);
        pending.add(new Batch(type, now, flawed));
    }

    long missed(long now) {
        long expired = 0;
        while (!pending.isEmpty() && now - pending.getFirst().at > MATCH) expired += pending.removeFirst().units;
        return expired;
    }

    private static long consume(ArrayDeque<Batch> queue, Type type, long amount, long now) {
        var iterator = queue.iterator();
        while (iterator.hasNext() && amount > 0) {
            Batch batch = iterator.next();
            if (batch.type != type || now - batch.at > MATCH) continue;
            long used = Math.min(batch.units, amount);
            batch.units -= used;
            amount -= used;
            if (batch.units == 0) iterator.remove();
        }
        return amount;
    }

    private void prune(long now) {
        for (var queue : java.util.List.of(credits, withdrawals, deposits, gifts, moved, reversed)) {
            while (!queue.isEmpty() && now - queue.getFirst().at > MATCH) queue.removeFirst();
        }
    }

    /** Gems that were given, not mined. Returns what was already counted as mined, to take back. */
    long gift(Type type, long units, long now) {
        prune(now);
        long left = consume(credits, type, units, now);
        if (left > 0) gifts.add(new Batch(type, now, left));
        return units - left;
    }

    void forgetInventory() {
        previous = null;
        previousFlawed = Map.of();
    }

    Map<Type, Long> inventory(Map<Type, Long> reading, long now) {
        return inventory(reading, Map.of(), false, now);
    }

    Map<Type, Long> inventory(Map<Type, Long> reading, Map<Type, Long> flawed, long now) {
        return inventory(reading, flawed, false, now);
    }

    /** @param menu whether a menu was open since the last reading: what is new then was bought, taken out or claimed */
    Map<Type, Long> inventory(Map<Type, Long> reading, Map<Type, Long> flawed, boolean menu, long now) {
        var old = previous;
        var oldFlawed = previousFlawed;
        previous = Map.copyOf(reading);
        previousFlawed = Map.copyOf(flawed);
        if (old == null) return Map.of();
        prune(now);
        var gains = new EnumMap<Type, Long>(Type.class);
        for (Type type : Type.values()) {
            long delta = reading.getOrDefault(type, 0L) - old.getOrDefault(type, 0L);
            if (delta < 0) deposits.add(new Batch(type, now, -delta));
            if (delta <= 0 || !gate(now)) continue;
            long amount = consume(gifts, type, consume(withdrawals, type, delta, now), now);
            long received = flawed.getOrDefault(type, 0L) - oldFlawed.getOrDefault(type, 0L);
            long back = amount - consume(reversed, type, amount, now);
            if (menu && amount > back) moved.add(new Batch(type, now, amount - back));
            if (menu) amount = back;
            if (amount > 0) credits.add(record(gains, type, amount, received, now));
        }
        return gains;
    }

    Map<Type, Long> sack(Map<Type, Long> net, long now) {
        return sack(net, Map.of(), now);
    }

    /** Negative results reverse only actual inventory credits. Remember any excess for sack-first withdrawals. */
    Map<Type, Long> sack(Map<Type, Long> net, Map<Type, Long> flawed, long now) {
        if (!gate(now)) return Map.of();
        prune(now);
        var gains = new EnumMap<Type, Long>(Type.class);
        net.forEach((type, delta) -> {
            if (delta < 0) {
                long counted = consume(moved, type, -delta, now);
                long remaining = consume(credits, type, counted, now);
                if (remaining > 0) withdrawals.add(new Batch(type, now, remaining));
                if (remaining < counted) {
                    gains.put(type, remaining - counted);
                    reversed.add(new Batch(type, now, counted - remaining));
                }
            } else {
                long amount = consume(gifts, type, consume(deposits, type, delta, now), now);
                if (amount > 0) record(gains, type, amount, flawed.getOrDefault(type, 0L), now);
            }
        });
        return gains;
    }

    private Batch record(Map<Type, Long> gains, Type type, long amount, long flawed, long now) {
        mining(now);
        gains.put(type, amount);
        long eligible = Math.max(0, Math.min(flawed, amount / Gem.Tier.FLAWED.rough().orElseThrow()));
        matched += eligible - consume(pending, type, eligible, now);
        var batch = new Batch(type, now, amount);
        window.add(batch);
        return batch;
    }

    long takeMatched() {
        long count = matched;
        matched = 0;
        return count;
    }
}
