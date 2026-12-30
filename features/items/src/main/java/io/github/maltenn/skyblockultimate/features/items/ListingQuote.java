package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
import java.util.OptionalDouble;

/**
 * Stack totals. A zero price means there is no valid undercut.
 *
 * @param claimTax at the rate given as {@code claim}, see {@link AuctionFees#claimRate}
 * @param step the price was cut to the end of a cheaper listing rate, where the player keeps more
 */
record ListingQuote(long price, double lowest, double usual, double fee, double claimTax, String flag, boolean step) {
    private static final long MAX = ListingFees.MAX;

    static ListingQuote quote(OptionalDouble unit, OptionalDouble typical, OptionalDouble npc,
                              int count, boolean bin, boolean common, String mode, long percent, double claim) {
        return quote(unit, typical, npc, count, bin, common, mode, percent, 0, claim);
    }

    static ListingQuote quote(OptionalDouble unit, OptionalDouble typical, OptionalDouble npc,
                              int count, boolean bin, boolean common, String mode, long percent, long timeFee, double claim) {
        return quote(unit, unit, typical, npc, count, bin, common, mode, percent, timeFee, claim);
    }

    /** @param ask what to undercut, where that is not the lowest BIN itself ({@link ListingPrice}) */
    static ListingQuote quote(OptionalDouble unit, OptionalDouble ask, OptionalDouble typical, OptionalDouble npc,
                              int count, boolean bin, boolean common, String mode, long percent, long timeFee, double claim) {
        double lowest = unit.orElse(0) * count;
        double undercut = ask.orElse(0) * count;
        double usual = typical.orElse(0) * count;
        if (!(lowest > 1) || !Double.isFinite(lowest) || !(undercut > 1) || !Double.isFinite(undercut)) {
            return new ListingQuote(0, lowest, usual, 0, 0, "no_data", false);
        }
        long price = Math.max(1, (long) (undercut - 1));
        if ("round".equals(mode)) {
            long step = 1;
            while (price / step >= 1000) {
                step *= 10;
            }
            price -= price % step;
        }
        price = Math.min(price, MAX);
        long best = bin && "round".equals(mode) ? ListingFees.best(price, claim) : price;
        boolean stepped = best < price;
        price = best;
        long cap = common && npc.isPresent() ? Math.max(1, (long) (npc.getAsDouble() * 5 * count)) : MAX;
        String flag = "ok";
        if (price > cap) {
            price = cap;
            stepped = false;
            flag = "npc_cap";
        } else if (usual > 0 && lowest * 100 < usual * (100 - percent)) {
            flag = "low_outlier";
        } else if (usual > 0 && lowest * 100 > usual * (100 + percent)) {
            flag = "above_usual";
        }
        return new ListingQuote(price, lowest, usual, ListingFees.listing(price, bin) + timeFee,
                AuctionFees.claim(price, claim), flag, stepped);
    }

    long net() {
        return Math.round(price - fee - claimTax);
    }
}
