package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.MiningTab.compact;

import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * One immutable quote per block. Missing quotes never suppress other rewards.
 *
 * @param partial whether loot without an NPC price is left out, where only NPC prices count
 */
record CorpseLedger(CorpseLoot.Looted block, List<Reward> rewards, long powderCoins, long loot,
                    long cost, boolean missingKey, boolean partial) {
    private static final List<String> LEVELS = List.of("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X");

    private static final String ESSENCE = " Essence";

    /** Counts blocks whose value misses loot without an NPC price. */
    static final String PARTIAL = "npc_unpriced.";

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
        // Nobody bought the key at the market where only NPC prices count.
        boolean npc = npcOnly(prices);
        var key = block.type().key().filter(ignored -> !block.keySaved() && !npc);
        double cost = key.map(id -> keyPrice(prices, id, buy)).orElse(0.0);
        return new CorpseLedger(block, List.copyOf(rewards), powderCoins, loot, Math.round(cost),
                key.isPresent() && cost <= 0, npc && rewards.stream().anyMatch(reward -> !reward.priced()));
    }

    static boolean npcOnly(Prices prices) {
        return prices.valuation() == Valuation.NPC;
    }

    static Optional<String> priceId(Prices prices, String name) {
        String prefix = "Enchanted Book (";
        if (name.startsWith(prefix) && name.endsWith(")")) {
            int split = name.lastIndexOf(' ');
            if (split <= prefix.length()) return Optional.empty();
            int level = LEVELS.indexOf(name.substring(split + 1, name.length() - 1)) + 1;
            if (level == 0) return Optional.empty();
            return Optional.of(ProductNames.book(name.substring(prefix.length(), split), level));
        }
        var id = prices.idForName(name);
        if (id.isEmpty() && name.endsWith(ESSENCE)) {
            return Optional.of("ESSENCE_" + name.substring(0, name.length() - ESSENCE.length()).toUpperCase(Locale.ROOT));
        }
        return id;
    }

    /** What one sells for, or 0 when that is unknown. */
    static double price(Prices prices, String id) {
        if (npcOnly(prices)) return prices.worthOf(id).orElse(0);
        double market = prices.bazaarSell(id).orElse(0);
        if (market <= 0) market = prices.averageBin(id, 1).orElse(0);
        if (market <= 0) market = prices.averageBin(id, 3).orElse(0);
        if (market <= 0) market = prices.lowestBin(id).orElse(0);
        return Math.max(prices.npcSell(id).orElse(0), market);
    }

    /** A cost at the market. Ask {@link #npcOnly} first: there it is left out. */
    static double keyPrice(Prices prices, String id, boolean buy) {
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
        if (partial) tracker.add(PARTIAL + type, 1);
        tracker.add("powder", block.powder());
        tracker.add("hotm_xp", block.hotmXp());
        tracker.add("key_cost." + type, cost);
        tracker.add("loot." + type, loot);
        tracker.add("coins", profit());
        if (powderCoins > 0) tracker.add("powder_coins", powderCoins);
    }

    static final String UNKNOWN = "price unknown";

    static String signed(long coins) {
        return (coins > 0 ? "+" : "") + compact(coins);
    }

    /** {@code or more} marks a total that misses loot without an NPC price. With nothing else in it, it is unknown. */
    static String amount(long coins, boolean partial) {
        if (!partial) return signed(coins);
        return coins == 0 ? UNKNOWN : signed(coins) + " or more";
    }

    String net() { return missingKey ? UNKNOWN : amount(profit(), partial); }

    String hover() {
        List<String> lines = new ArrayList<>();
        for (Reward reward : rewards) {
            lines.add(reward.name() + (reward.count() > 1 ? " ×" + reward.count() : "")
                    + "  " + (reward.priced() ? compact(reward.value()) : "no price"));
        }
        block.type().key().ifPresent(key -> lines.add(MiningTab.titleCase(key.replace('_', ' '))
                + " " + (block.keySaved() ? "saved" : missingKey ? "no price" : cost == 0 ? "used" : signed(-cost))));
        if (block.powder() > 0) lines.add("Glacite Powder +" + compact(block.powder())
                + (powderCoins > 0 ? " (" + compact(powderCoins) + " coins)" : ""));
        if (block.hotmXp() > 0) lines.add("HotM XP +" + compact(block.hotmXp()));
        lines.add("Net " + net());
        return String.join("\n", lines);
    }
}
