package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.ItemEstimate;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * What to undercut when an item goes up for sale: the cheapest copy that is at least as good, not the cheapest of any
 * kind. A recombobulated Reaper Orb was suggested at the price of a plain one, 15M too low (Marc, 2026-12-30).
 *
 * @param key the price key of the copies compared with
 * @param lowest their lowest BIN, for one item
 * @param ask the price to undercut, for one item
 */
record ListingPrice(String key, OptionalDouble lowest, OptionalDouble ask, Basis basis) {
    enum Basis {
        /** The lowest BIN of copies like it. */
        LOWEST,
        /** Its upgrades are worth more than the cheapest copy says. */
        UPGRADES,
        /** Copies like it cost more than putting the upgrades on a plain one. */
        BUILD,
        /** Copies like it cost far more than the parts with a price, and one part has none: nobody can tell which is right. */
        DOUBT
    }

    /** A copy that is ready may cost this much more than building it. */
    private static final double READY = 1.1;
    /** An estimate this close to the lowest BIN is no reason to ask for more. */
    private static final double CLOSE = 1.05;
    /** With a part that has no price, a copy this many times dearer than the others together is no price to go by. */
    private static final double DOUBTED = 2;
    /** A "copy like it" above this many times the estimate is one seller's hope, or carries far more. */
    private static final double BELIEVED = 1.25;

    static ListingPrice of(SkyblockItem item, Prices prices, ItemUpgrades upgrades) {
        String key = prices.upgradedKey(item);
        var lowest = prices.lowestBin(key);
        var estimate = ItemEstimate.of(item, prices, upgrades).filter(ItemEstimate::upgraded);
        if (lowest.isEmpty() || estimate.isEmpty()) return new ListingPrice(key, lowest, lowest, Basis.LOWEST);
        double like = lowest.getAsDouble();
        // With few or no clean copies listed the base may be too high: any copy's price is the safe one.
        double base = estimate.get().base().coins();
        double over = estimate.get().base().clean() ? 0
                : base - Math.min(base, prices.lowestBin(prices.exactKey(item)).orElse(base));
        double worth = estimate.get().total() - over;
        double build = (estimate.get().raw() - over) * READY;
        if (worth > like * CLOSE) return new ListingPrice(key, lowest, OptionalDouble.of(worth), Basis.UPGRADES);
        if (!estimate.get().partial() && like > build) {
            return new ListingPrice(key, lowest, OptionalDouble.of(build), Basis.BUILD);
        }
        boolean doubt = estimate.get().partial() && like > build * DOUBTED;
        return new ListingPrice(key, lowest, lowest, doubt ? Basis.DOUBT : Basis.LOWEST);
    }

    /** The key to judge a price by: copies like it, unless what those ask is far above what the upgrades are worth. */
    static String market(SkyblockItem item, Prices prices, OptionalDouble estimate) {
        String plain = prices.exactKey(item);
        String like = prices.upgradedKey(item);
        if (like.equals(plain) || estimate.isEmpty()) return plain;
        return prices.lowestBin(like).orElse(0) <= estimate.getAsDouble() * BELIEVED ? like : plain;
    }

    /** What the copies behind a key have in common: {@code recombobulated}, {@code 5+ stars, recombobulated}. */
    static Optional<String> words(String key) {
        String stars = key.contains("+10STAR") ? "10+ stars" : key.contains("+5STAR") ? "5+ stars" : "";
        boolean recombobulated = key.endsWith("+RECOMB");
        if (stars.isEmpty() && !recombobulated) return Optional.empty();
        return Optional.of(stars + (recombobulated ? (stars.isEmpty() ? "" : ", ") + "recombobulated" : ""));
    }
}
