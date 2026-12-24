package io.github.maltenn.skyblockultimate.api.price;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/**
 * What the Auction House keeps of a Buy It Now sale. Every price is the whole listing's, so
 * multiply by the stack count first: the rate depends on it. The listing duration costs extra.
 * The rates come from the wiki and are not checked live.
 */
@Experimental
public final class AuctionFees {
    private static final double CLAIM = .01;
    private static final double CLAIM_FREE = 1_000_000;

    private AuctionFees() {
    }

    /** Paid when listing. */
    public static double binListing(double price) {
        return price * (price < 10_000_000 ? .01 : price <= 100_000_000 ? .02 : .025);
    }

    /** Taken when collecting the coins. It never brings a payout below one million. */
    public static double claim(double price) {
        return Math.min(price * CLAIM, Math.max(0, price - CLAIM_FREE));
    }

    /** What is left of a sale at this price. */
    public static double afterBin(double price) {
        return price - binListing(price) - claim(price);
    }
}
