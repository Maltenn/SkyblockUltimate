package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.Pattern;

/** What the player keeps of any price they choose, and the price it takes to keep an amount. Duration is extra. */
final class ListingFees {
    static final long MAX = 50_000_000_000L;
    /** The highest BIN prices of the two cheaper listing rates, see {@link AuctionFees#binListing}. */
    private static final long[] STEPS = {9_999_999, 100_000_000};
    // Wiki rate, unverified.
    private static final double CLASSIC = .05;
    private static final Pattern AMOUNT = Pattern.compile("(?<n>[0-9][0-9,]{0,18}(?:[.][0-9]{1,9})?)(?<unit>[kmb]?)");

    private ListingFees() {}

    static double listing(double price, boolean bin) {
        return bin ? AuctionFees.binListing(price) : price * CLASSIC;
    }

    static double keep(double price, boolean bin) {
        return price - listing(price, bin) - AuctionFees.claim(price);
    }

    /** Just above a step of the BIN fee, the last price below it sells easier and keeps as much or more. */
    static long best(long price) {
        for (long step : STEPS) {
            if (price > step && keep(step, true) >= keep(price, true)) return step;
        }
        return price;
    }

    /** The lowest whole BIN price that keeps at least this much. */
    static long priceToKeep(double amount) {
        long low = 0;
        for (long high : new long[] {STEPS[0], STEPS[1], Long.MAX_VALUE / 1024}) {
            double rate = AuctionFees.binListing(high) / high;
            // Without the claim tax, then with all of it. In between the tax eats whatever the price adds.
            for (double share : new double[] {1 - rate, 1 - rate - .01}) {
                long price = (long) Math.ceil(amount / share - 1e-6);
                if (price > low && price <= high && keep(price, true) >= amount - .01) return price;
            }
            low = high;
        }
        return Long.MAX_VALUE;
    }

    /** {@code 12500000}, {@code 12,500,000} or {@code 12.5m}. */
    static long coins(String text) {
        var match = AMOUNT.matcher(text.strip().toLowerCase(Locale.ROOT));
        if (match.matches()) {
            int zeros = switch (match.group("unit")) {
                case "k" -> 3;
                case "m" -> 6;
                case "b" -> 9;
                default -> 0;
            };
            var value = new BigDecimal(match.group("n").replace(",", "")).movePointRight(zeros);
            if (value.compareTo(BigDecimal.ONE) >= 0 && value.compareTo(BigDecimal.valueOf(MAX)) <= 0) {
                return value.longValue();
            }
        }
        throw new IllegalArgumentException("Type a price from 1 to 50b, for example /sbu fee 12.5m");
    }

    /** {@code /sbu fee 12.5m}, {@code /sbu fee 12.5m auction} and {@code /sbu fee keep 10m}. */
    static String command(String input) {
        String text = input.strip().toLowerCase(Locale.ROOT);
        if (text.startsWith("keep ")) {
            long amount = coins(text.substring(5));
            long price = priceToKeep(amount);
            if (price > MAX) throw new IllegalArgumentException("No price up to 50B keeps that much");
            return "List a BIN for " + exact(price) + " to keep " + Format.coins(amount) + " · fee to list "
                    + Format.coins(listing(price, true));
        }
        boolean bin = !text.endsWith(" auction");
        long price = coins(bin ? text : text.substring(0, text.length() - 8));
        String line = "You keep " + exact(Math.round(keep(price, bin))) + " of " + Format.coins(price)
                + " · fee to list " + Format.coins(listing(price, bin)) + ", to collect "
                + Format.coins(AuctionFees.claim(price));
        long best = bin ? best(price) : price;
        return best == price ? line : line + " · " + exact(best) + " keeps " + exact(Math.round(keep(best, true)));
    }

    static String exact(long value) {
        return String.format(Locale.ROOT, "%,d", value);
    }
}
