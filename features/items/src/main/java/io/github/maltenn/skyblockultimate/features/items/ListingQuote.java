package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
import java.util.OptionalDouble;

/** Stack totals. A zero price means there is no valid undercut. */
record ListingQuote(long price, double lowest, double usual, double fee, double claimTax, String flag) {
    // Wiki rate, unverified. Duration is extra.
    private static final double CLASSIC = .05;
    private static final long MAX = 50_000_000_000L;

    static ListingQuote quote(OptionalDouble unit, OptionalDouble typical, OptionalDouble npc,
                              int count, boolean bin, boolean common, String mode, long percent) {
        double lowest = unit.orElse(0) * count;
        double usual = typical.orElse(0) * count;
        if (!(lowest > 1) || !Double.isFinite(lowest)) {
            return new ListingQuote(0, lowest, usual, 0, 0, "no_data");
        }
        long price = Math.max(1, (long) (lowest - 1));
        if ("round".equals(mode)) {
            long step = 1;
            while (price / step >= 1000) {
                step *= 10;
            }
            price -= price % step;
        }
        price = Math.min(price, MAX);
        long cap = common && npc.isPresent() ? Math.max(1, (long) (npc.getAsDouble() * 5 * count)) : MAX;
        String flag = "ok";
        if (price > cap) {
            price = cap;
            flag = "npc_cap";
        } else if (usual > 0 && lowest * 100 < usual * (100 - percent)) {
            flag = "low_outlier";
        } else if (usual > 0 && lowest * 100 > usual * (100 + percent)) {
            flag = "above_usual";
        }
        double fee = bin ? AuctionFees.binListing(price) : price * CLASSIC;
        return new ListingQuote(price, lowest, usual, fee, AuctionFees.claim(price), flag);
    }

    long net() {
        return Math.round(price - fee - claimTax);
    }
}
