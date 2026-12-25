package io.github.maltenn.skyblockultimate.features.items;

import java.time.Instant;
import java.util.Optional;
import java.util.function.LongSupplier;

final class ExperimentBook {
    interface Store {
        void add(String key, long amount);
        long total(String key);
        long session(String key);
        Optional<String> label(String key);
        void setLabel(String key, String value);
        default void replace(String key, long value) { add(key, value - total(key)); }
    }

    final Store store;
    private final LongSupplier rate;

    ExperimentBook(Store store, LongSupplier rate) {
        this.store = store;
        this.rate = rate;
    }

    void claim(RewardScreen.Reading reading, RewardPricer.Quote quote, Instant now) {
        if (reading.task() == ExperimentTask.SUPERPAIRS) {
            store.add("attempts.superpairs", 1);
            store.add("attempts." + reading.tier().id(), 1);
        } else {
            store.add("addons." + reading.task().id(), 1);
        }
        store.add("xp", quote.xp());
        store.add("loot", quote.loot());
        if (quote.unpriced()) store.add("unpriced", 1);
        for (var line : quote.lines()) store.add("items." + line.label(), line.count());
        store.replace("last_claim", now.getEpochSecond());
    }

    void startDay(Instant now) {
        String day = now.toString().substring(0, 10);
        if (store.label("day").filter(day::equals).isPresent()) return;
        store.setLabel("day", day);
        store.replace("opening_net", store.total("loot") - costs());
        store.replace("opening_bits", bits());
    }

    long today() { return profit() - store.total("opening_net") + store.total("opening_bits") * rate.getAsLong(); }
    void cost(String kind, long coins) {
        store.add(kind, coins);
        store.add("costs", coins);
    }
    static int charge(int number) {
        return switch (number) {
            case 1 -> 150;
            case 2 -> 300;
            case 3 -> 500;
            default -> throw new IllegalArgumentException("Invalid charge");
        };
    }
    void bits(long amount) { store.add("bits", amount); }
    /** Playing time of one game, from its board opening to its last card. */
    void played(ExperimentTask task, long millis) {
        store.add("millis", millis);
        store.add("millis." + task.id(), millis);
    }

    long seconds() { return store.total("millis") / 1000; }

    /** Profit per hour of play this session, 0 before five minutes: Bits and bottles are bought in one go. */
    long perHour() {
        long millis = store.session("millis");
        return millis < 300_000 ? 0 : Math.round(sessionProfit() * 3_600_000.0 / millis);
    }

    void unclaimed() { store.add("unclaimed", 1); }
    long costs() { return store.total("costs"); }
    long bits() { return store.total("bits"); }
    long profit() { return store.total("loot") - costs() - bits() * rate.getAsLong(); }
    long sessionProfit() {
        return store.session("loot") - store.session("costs") - store.session("bits") * rate.getAsLong();
    }
    long perAttempt() { return divide(profit(), store.total("attempts.superpairs")); }
    long sessionPerAttempt() { return divide(sessionProfit(), store.session("attempts.superpairs")); }
    private static long divide(long profit, long attempts) { return attempts == 0 ? 0 : profit / attempts; }
}
