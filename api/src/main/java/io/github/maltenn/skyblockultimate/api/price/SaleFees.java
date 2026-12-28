package io.github.maltenn.skyblockultimate.api.price;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;

/**
 * What selling a drop costs right now, for features that set a drop's worth against coins the player pays. Only for
 * what is sold: a key or a feather that is bought costs its full price. Work figures out again when
 * {@link BazaarTax#PERCENT} or {@link AuctionFees#CLAIM_PERCENT} changes.
 *
 * @param taken whether sales cost anything at all
 * @param bazaar the part the Bazaar keeps, for example 0.0125
 * @param claim what collecting from the Auction House costs, for example 0.01
 */
@Experimental
public record SaleFees(boolean taken, double bazaar, double claim) {
    public static final SaleFees NONE = new SaleFees(false, 0, 0);

    public static SaleFees of(ValueReader values) {
        return new SaleFees(true, BazaarTax.points(values) / 10_000d, AuctionFees.claimRate(values));
    }

    public double afterBazaar(double coins) {
        return taken ? coins * (1 - bazaar) : coins;
    }

    /** @param coins the price of the whole listing */
    public double afterBin(double coins) {
        return taken ? AuctionFees.afterBin(coins, claim) : coins;
    }

    /** What is left of {@code coins} that {@link Prices#worthOf} gave for this price key, times the count. */
    public double after(Prices prices, String priceKey, double coins) {
        if (prices.valuation() == Valuation.NPC) return coins;
        if (prices.bazaarSell(priceKey).isPresent()) return afterBazaar(coins);
        return prices.lowestBin(priceKey).isPresent() ? afterBin(coins) : coins;
    }
}
