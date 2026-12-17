package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.MiningTab.compact;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;

/** One immutable quote per block. Missing quotes never suppress other rewards. */
record CorpseLedger(CorpseLoot.Looted block, List<Reward> rewards, long powderCoins, long loot,
                    long cost, boolean missingKey) {
    private static final List<String> LEVELS = List.of("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X");

    record Reward(String name, long count, long value, boolean priced) {}

    static CorpseLedger quote(CorpseLoot.Looted block, Prices prices, boolean buy, double powderRate) {
        long powderCoins = Math.round(block.powder() * powderRate);
        long loot = powderCoins;
        List<Reward> rewards = new ArrayList<>();
        for (var item : block.items()) {
            double unit = priceId(prices, item.name()).map(id -> price(prices, id)).orElse(0.0);
            long value = Math.round(unit * item.count());
            rewards.add(new Reward(item.name(), item.count(), value, unit > 0));
            loot += value;
        }
        rewards.sort(Comparator.comparingLong(Reward::value).reversed());
        var key = block.type().key().filter(ignored -> !block.keySaved());
        double cost = key.map(id -> keyPrice(prices, id, buy)).orElse(0.0);
        return new CorpseLedger(block, List.copyOf(rewards), powderCoins, loot, Math.round(cost),
                key.isPresent() && cost <= 0);
    }

    private static Optional<String> priceId(Prices prices, String name) {
        String prefix = "Enchanted Book (";
        if (name.startsWith(prefix) && name.endsWith(")")) {
            int split = name.lastIndexOf(' ');
            if (split <= prefix.length()) return Optional.empty();
            int level = LEVELS.indexOf(name.substring(split + 1, name.length() - 1)) + 1;
            if (level == 0) return Optional.empty();
            String enchant = name.substring(prefix.length(), split).toUpperCase(Locale.ROOT).replace(' ', '_');
            return Optional.of("ENCHANTMENT_" + enchant + "_" + level);
        }
        return prices.idForName(name);
    }

    private static double price(Prices prices, String id) {
        double market = prices.bazaarSell(id).orElse(0);
        if (market <= 0) market = prices.averageBin(id, 1).orElse(0);
        if (market <= 0) market = prices.averageBin(id, 3).orElse(0);
        if (market <= 0) market = prices.lowestBin(id).orElse(0);
        return Math.max(prices.npcSell(id).orElse(0), market);
    }

    private static double keyPrice(Prices prices, String id, boolean buy) {
        OptionalDouble preferred = buy ? prices.bazaarBuy(id) : prices.bazaarSell(id);
        if (preferred.orElse(0) > 0) return preferred.getAsDouble();
        double other = (buy ? prices.bazaarSell(id) : prices.bazaarBuy(id)).orElse(0);
        if (other > 0) return other;
        double median = prices.averageBin(id, 1).orElse(0);
        return median > 0 ? median : prices.lowestBin(id).orElse(0);
    }

    long profit() { return loot - cost; }

    void recordTo(Tracker tracker) {
        String type = block.type().id();
        tracker.add("corpses." + type, 1);
        if (block.type() == CorpseType.UNKNOWN) tracker.add("corpse_unknown", 1);
        if (block.type().key().isPresent()) {
            tracker.add((block.keySaved() ? "keys_saved." : "keys.") + type, 1);
            if (missingKey) tracker.add("keys_unpriced." + type, 1);
        }
        for (Reward reward : rewards) {
            tracker.add("count." + reward.name(), reward.count());
            if (reward.priced()) tracker.add("item." + reward.name(), reward.value());
            else tracker.add("unpriced." + reward.name(), reward.count());
        }
        tracker.add("powder", block.powder());
        tracker.add("hotm_xp", block.hotmXp());
        tracker.add("key_cost." + type, cost);
        tracker.add("loot." + type, loot);
        tracker.add("coins", profit());
    }

    static String signed(long coins) {
        return (coins > 0 ? "+" : "") + compact(coins);
    }

    String net() { return missingKey ? "?" : signed(profit()); }

    String hover() {
        List<String> lines = new ArrayList<>();
        for (Reward reward : rewards) {
            lines.add(reward.name() + (reward.count() > 1 ? " ×" + reward.count() : "")
                    + "  " + (reward.priced() ? compact(reward.value()) : "?"));
        }
        block.type().key().ifPresent(key -> lines.add(MiningTab.titleCase(key.replace('_', ' '))
                + " " + (block.keySaved() ? "saved" : missingKey ? "?" : signed(-cost))));
        if (block.powder() > 0) lines.add("Glacite Powder +" + compact(block.powder())
                + (powderCoins > 0 ? " (" + compact(powderCoins) + " coins)" : ""));
        if (block.hotmXp() > 0) lines.add("HotM XP +" + compact(block.hotmXp()));
        lines.add("Net " + net());
        return String.join("\n", lines);
    }
}
