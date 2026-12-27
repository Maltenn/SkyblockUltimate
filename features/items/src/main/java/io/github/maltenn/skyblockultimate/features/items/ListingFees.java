package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
import java.math.BigDecimal;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/** What the player keeps of any price they choose, and the price it takes to keep an amount. A time adds a flat fee. */
final class ListingFees {
    static final long MAX = 50_000_000_000L;
    /** The highest BIN prices of the two cheaper listing rates, see {@link AuctionFees#binListing}. */
    private static final long[] STEPS = {9_999_999, 100_000_000};
    // Wiki rate, unverified.
    private static final double CLASSIC = .05;
    private static final double WORTH_WAITING = 100_000;
    private static final Pattern AMOUNT = Pattern.compile("(?<n>[0-9][0-9,]{0,18}(?:[.][0-9]{1,9})?)(?<unit>[kmb]?)");

    private ListingFees() {}

    static double listing(double price, boolean bin) {
        return bin ? AuctionFees.binListing(price) : price * CLASSIC;
    }

    /** @param claim what collecting costs, {@link AuctionFees#claimRate} */
    static double keep(double price, boolean bin, double claim) {
        return price - listing(price, bin) - AuctionFees.claim(price, claim);
    }

    /** Just above a step of the BIN fee, the last price below it sells easier and keeps as much or more. */
    static long best(long price, double claim) {
        for (long step : STEPS) {
            if (price > step && keep(step, true, claim) >= keep(price, true, claim)) return step;
        }
        return price;
    }

    /** The lowest whole BIN price that keeps at least this much. */
    static long priceToKeep(double amount, double claim) {
        long low = 0;
        for (long high : new long[] {STEPS[0], STEPS[1], Long.MAX_VALUE / 1024}) {
            double rate = AuctionFees.binListing(high) / high;
            // Without the claim tax, then with all of it. In between the tax eats whatever the price adds.
            for (double share : new double[] {1 - rate, 1 - rate - claim}) {
                long price = (long) Math.ceil(amount / share - 1e-6);
                if (price > low && price <= high && keep(price, true, claim) >= amount - .01) return price;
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
        throw usage();
    }

    private static IllegalArgumentException usage() {
        return new IllegalArgumentException("Type a price from 1 to 50b and optional hours or days, "
                + "like /sbu fee 500k 14d, /sbu fee 5m auction 6h or /sbu fee keep 10m");
    }

    static String command(String input, double claim) {
        String[] words = input.strip().toLowerCase(Locale.ROOT).split("\\s+");
        boolean target = words[0].equals("keep");
        int index = target ? 1 : 0;
        if (index >= words.length) throw usage();
        long amount = coins(words[index++]);
        boolean bin = true;
        int hours = 0;
        for (; index < words.length; index++) {
            String word = words[index];
            if (word.equals("auction") && bin && !target) {
                bin = false;
            } else if (hours == 0 && word.matches("[1-9][0-9]{0,2}[hd]")) {
                hours = Integer.parseInt(word.substring(0, word.length() - 1)) * (word.endsWith("d") ? 24 : 1);
                if (hours > 336) throw new IllegalArgumentException("Use 1h to 14d, like /sbu fee 500k 14d");
            } else {
                throw usage();
            }
        }
        long fee = 0;
        String time = "";
        if (hours > 0) {
            var estimate = ListingTime.estimate(hours);
            if (estimate.isEmpty()) return "Unknown fee for " + ListingTime.label(hours)
                    + ". Check the time in Create BIN Auction or Create Auction.";
            fee = estimate.getAsLong();
            time = " · " + ListingTime.label(hours) + " ~" + exact(fee);
        }
        long price = target ? priceToKeep(amount + fee, claim) : amount;
        if (price > MAX) throw new IllegalArgumentException("No price up to 50B keeps that much. Try /sbu fee keep 10m");
        double total = listing(price, bin) + fee;
        String cost = hours == 0 ? Format.coins(total) : exact(Math.round(total));
        if (target) {
            return "List a BIN for " + exact(price) + " to keep " + Format.coins(amount) + " · fee to list "
                    + cost + time + later(price, claim).map(more -> " · " + more).orElse("");
        }
        String line = "You keep " + exact(Math.round(keep(price, bin, claim) - fee)) + " of " + Format.coins(price)
                + " · fee to list " + cost + ", to collect " + Format.coins(AuctionFees.claim(price, claim)) + time;
        long best = bin ? best(price, claim) : price;
        if (best != price) line += " · " + exact(best) + " keeps " + exact(Math.round(keep(best, true, claim) - fee));
        return line + later(price, claim).map(more -> " · " + more).orElse("");
    }

    /** What waiting for the next mayor saves, while Quad Taxes make collecting dear and only when it is worth the wait. */
    static Optional<String> later(double price, double claim) {
        double saved = AuctionFees.claim(price, claim) - AuctionFees.claim(price, AuctionFees.USUAL_CLAIM);
        return saved < WORTH_WAITING ? Optional.empty()
                : Optional.of("Quad Taxes: +" + Format.coins(saved) + " if you collect after this term");
    }

    static String exact(long value) {
        return String.format(Locale.ROOT, "%,d", value);
    }
}
