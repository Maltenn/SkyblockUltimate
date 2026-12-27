package io.github.maltenn.skyblockultimate.api.price;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;

/**
 * What the Auction House keeps of a Buy It Now sale. Every price is the whole listing's, so
 * multiply by the stack count first: the rate depends on it. The listing duration costs extra.
 * While a mayor with Quad Taxes rules, only the tax on collecting is four times as high. Every feature that
 * shows coins after fees takes that rate from {@link #claimRate} and works its figures out again when
 * {@link #CLAIM_PERCENT} changes. The rates come from the wiki and are not checked live.
 */
@Experimental
public final class AuctionFees {
    /** What collecting costs under any other mayor, as a part of the price. */
    public static final double USUAL_CLAIM = .01;
    /** What collecting costs now, in percent: 1, or 4 with Quad Taxes. */
    public static final ValueKey<Double> CLAIM_PERCENT = ValueKey.of("prices.auction_tax_percent", Double.class);
    private static final double CLAIM_FREE = 1_000_000;

    private AuctionFees() {
    }

    /** What collecting costs now, as a part of the price. */
    public static double claimRate(ValueReader values) {
        return values.get(CLAIM_PERCENT).map(percent -> percent / 100).orElse(USUAL_CLAIM);
    }

    /** Paid when listing. */
    public static double binListing(double price) {
        return price * (price < 10_000_000 ? .01 : price <= 100_000_000 ? .02 : .025);
    }

    /** Taken when collecting the coins, at this {@link #claimRate}. It never brings a payout below one million. */
    public static double claim(double price, double rate) {
        return Math.min(price * rate, Math.max(0, price - CLAIM_FREE));
    }

    /** What is left of a sale at this price, collected at this {@link #claimRate}. */
    public static double afterBin(double price, double rate) {
        return price - binListing(price) - claim(price, rate);
    }
}
