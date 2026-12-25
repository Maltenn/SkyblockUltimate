package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import static io.github.maltenn.skyblockultimate.features.mining.CorpseLedger.signed;
import static io.github.maltenn.skyblockultimate.features.mining.MiningTab.compact;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

record NucleusLedger(NucleusLoot.Block block, List<NucleusCosts.Cost> costs, List<Reward> rewards,
                     long loot, long cost, long powderCoins, boolean partial, boolean npcPartial) {
    /** Counts runs whose value misses loot without an NPC price. */
    static final String NPC_PARTIAL = "npc_unpriced";

    record Reward(String name, long count, long value, boolean priced) {}

    static NucleusLedger quote(NucleusLoot.Block block, List<NucleusCosts.Cost> costs, Prices prices,
                               double powderRate, List<String> bookKeys) {
        var items = new LinkedHashMap<String, Reward>();
        for (var item : block.items()) {
            double unit = CorpseLedger.priceId(prices, item.name()).map(id -> CorpseLedger.price(prices, id)).orElse(0.0);
            add(items, item.name(), item.count(), unit);
        }
        long powder = Math.round(block.powder().values().stream().mapToLong(Long::longValue).sum() * powderRate);
        for (String key : bookKeys) addBook(items, prices, key);
        int remaining = block.untypedBooks() - bookKeys.size();
        if (remaining > 0) add(items, "Enchanted Book", remaining, 0);
        return summarize(block, costs, items, powder, CorpseLedger.npcOnly(prices));
    }

    // Preserve every already quoted stack while waiting for inventory identification.
    NucleusLedger resolve(Prices prices, String key) {
        var items = new LinkedHashMap<String, Reward>();
        for (var reward : rewards) items.put(reward.name(), reward);
        var unknown = items.remove("Enchanted Book");
        if (unknown == null) return this;
        addBook(items, prices, key);
        if (unknown.count() > 1) add(items, "Enchanted Book", unknown.count() - 1, 0);
        return summarize(block, costs, items, powderCoins, npcPartial || CorpseLedger.npcOnly(prices));
    }

    private static void addBook(Map<String, Reward> items, Prices prices, String key) {
        String name = prices.nameForId(key).filter(n -> !n.equals("Enchanted Book")).orElse(key);
        add(items, name, 1, CorpseLedger.price(prices, key));
    }

    private static void add(Map<String, Reward> items, String name, long count, double unit) {
        items.merge(name, new Reward(name, count, Math.round(unit * count), unit > 0),
                (a, b) -> new Reward(name, a.count() + b.count(), a.value() + b.value(), a.priced() && b.priced()));
    }

    private static NucleusLedger summarize(NucleusLoot.Block block, List<NucleusCosts.Cost> costs,
                                           Map<String, Reward> items, long powder, boolean npc) {
        var rewards = items.values().stream().sorted(Comparator.comparingLong(Reward::value).reversed()).toList();
        return new NucleusLedger(block, List.copyOf(costs), rewards,
                powder + rewards.stream().mapToLong(Reward::value).sum(),
                costs.stream().mapToLong(NucleusCosts.Cost::value).sum(), powder,
                rewards.stream().anyMatch(r -> !r.priced()) || costs.stream().anyMatch(c -> !c.priced()),
                npc && rewards.stream().anyMatch(r -> !r.priced()));
    }

    long profit() { return loot - cost; }

    String net() { return costs.stream().allMatch(NucleusCosts.Cost::priced) ? CorpseLedger.amount(profit(), npcPartial) : CorpseLedger.UNKNOWN; }

    static String time(long seconds) {
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    String hover(long min) { return hover(min, 0); }

    String hover(long min, long seconds) {
        var lines = new ArrayList<String>();
        long cheap = 0, value = 0;
        for (var reward : rewards) {
            if (reward.priced() && reward.value() < min) {
                cheap += reward.count();
                value += reward.value();
            } else {
                lines.add(reward.name() + (reward.count() > 1 ? " ×" + reward.count() : "")
                        + "  " + (reward.priced() ? compact(reward.value()) : "no price"));
            }
        }
        if (cheap > 0) lines.add(cheap + " cheaper item" + (cheap == 1 ? "" : "s") + "  " + compact(value));
        var parts = costs.stream().filter(c -> NucleusCosts.PARTS.contains(c.name())).toList();
        for (var charge : costs) {
            if (parts.contains(charge) && parts.stream().allMatch(NucleusCosts.Cost::priced)) {
                if (charge == parts.getFirst()) lines.add("Robot parts ×" + parts.size() + " "
                        + signed(-parts.stream().mapToLong(NucleusCosts.Cost::value).sum()));
            } else {
                lines.add(charge.name() + " " + (charge.priced() ? signed(-charge.value()) : "no price"));
            }
        }
        block.powder().forEach((kind, count) -> lines.add(MiningTab.titleCase(kind) + " Powder +" + compact(count)));
        if (powderCoins > 0) lines.add("Powder value " + signed(powderCoins));
        if (block.hotmXp() > 0) lines.add("HotM XP +" + compact(block.hotmXp()));
        if (seconds > 0) lines.add("Run " + time(seconds));
        lines.add("Net " + net());
        return String.join("\n", lines);
    }

    void recordTo(Tracker tracker, long seconds) {
        counters(seconds).forEach(tracker::add);
        labels(tracker);
    }

    // Tracker handles switch profiles before feature observers run. Save the provisional
    // quote on its original profile, then apply just the difference as each book arrives.
    void replaceQuote(Tracker tracker, NucleusLedger previous) {
        var delta = counters(0);
        previous.counters(0).forEach((key, value) -> delta.merge(key, -value, Long::sum));
        delta.forEach(tracker::add);
        labels(tracker);
    }

    private Map<String, Long> counters(long seconds) {
        var counters = new LinkedHashMap<String, Long>();
        java.util.function.ObjLongConsumer<String> add = (key, value) -> counters.merge(key, value, Long::sum);
        add.accept("runs", 1);
        add.accept("coins", profit());
        add.accept("loot", loot);
        add.accept("cost", cost);
        for (var charge : costs) {
            add.accept("cost." + charge.category(), charge.value());
            if (!charge.priced()) add.accept("unpriced." + charge.name(), charge.count());
        }
        for (var reward : rewards) {
            add.accept("count." + reward.name(), reward.count());
            add.accept("drops." + reward.name(), 1);
            if (reward.priced()) add.accept("item." + reward.name(), reward.value());
            else add.accept("unpriced." + reward.name(), reward.count());
        }
        block.powder().forEach((kind, count) -> {
            add.accept("powder." + kind, count);
            add.accept("powder", count);
        });
        add.accept("hotm_xp", block.hotmXp());
        if (npcPartial) add.accept(NPC_PARTIAL, 1);
        if (seconds > 0) {
            add.accept("run_seconds", seconds);
            add.accept("timed_runs", 1);
        }
        return counters;
    }

    private void labels(Tracker tracker) {
        boolean known = profit() != 0 || !npcPartial;
        if (known && profit() > tracker.label("best").flatMap(SavedNumbers::whole).orElse(Long.MIN_VALUE)) {
            tracker.setLabel("best", Long.toString(profit()));
        }
        tracker.setLabel("last", Long.toString(profit()));
    }
}
