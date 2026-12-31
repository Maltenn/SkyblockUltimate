package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.StringJoiner;

final class FairPrice {
    private FairPrice() {}

    enum Level { STEAL, CHEAP, FAIR, OVER, FAR_OVER, UNKNOWN }

    record Options(long cheapPercent, long overPercent, boolean upgrades, boolean unknownStars,
                   long maxAgeHours, boolean own) {}

    record Verdict(Level level, long percent, double reference, String basis, boolean uncertain, String reason) {
        boolean over() { return level == Level.OVER || level == Level.FAR_OVER; }
        boolean cheap() { return level == Level.CHEAP || level == Level.STEAL; }
    }

    record Market(double typical, String basis, double lowest, double npc) {
        /** @param estimate what one is worth with its upgrades; without it any copy counts */
        static Market read(SkyblockItem item, Prices prices, OptionalDouble estimate) {
            var key = ListingPrice.market(item, prices, estimate);
            int n = item.count();
            double lowest = prices.lowestBin(key).orElse(0) * n;
            double npc = prices.npcSell(item.id()).orElse(0) * n;
            for (int days : new int[]{3, 1}) {
                double median = prices.averageBin(key, days).orElse(0) * n;
                if (median > 0) return new Market(median, days + "d", lowest, npc);
            }
            return new Market(lowest, "lowest", lowest, npc);
        }
    }

    static boolean upgraded(SkyblockItem item) {
        return item.stars() > 0 || item.hotPotatoBooks() > 0 || item.recombobulated() || item.artOfWar()
                || !item.enchantments().isEmpty() || !item.gems().isEmpty()
                || !item.unlockedGemSlots().isEmpty();
    }

    /** What to say about the age of auction prices: nothing while they are under an hour old. */
    static Optional<String> ageNote(Prices prices, Instant now) {
        return ageNote("Auction prices", prices.lowestBinUpdated(), now);
    }

    /** The same for Bazaar prices, which are made every few minutes. Nothing where no market is used. */
    static Optional<String> bazaarNote(Prices prices, Instant now) {
        return prices.valuation() == Valuation.NPC ? Optional.empty() : ageNote("Bazaar prices", prices.bazaarUpdated(), now);
    }

    private static Optional<String> ageNote(String what, Optional<Instant> updated, Instant now) {
        return updated.map(made -> Duration.between(made, now).toHours()).filter(hours -> hours > 0)
                .map(hours -> what + " " + (hours < 48 ? hours + "h" : hours / 24 + "d") + " old");
    }

    static long staleHours(Prices prices, Instant now, long limit) {
        var updated = prices.lowestBinUpdated();
        if (updated.isEmpty()) return 0;
        var age = Duration.between(updated.get(), now);
        return age.compareTo(Duration.ofHours(limit)) > 0 ? age.toHours() : 0;
    }

    static Verdict judge(AuctionListing listing, Prices prices, OptionalDouble estimate, Options options, Instant now) {
        long age = staleHours(prices, now, options.maxAgeHours());
        if (age > 0) return unknown("prices " + age + "h old");
        var market = Market.read(listing.item(), prices, estimate);
        double typical = market.typical();
        long price = listing.price();
        var reasons = new StringJoiner(" · ");
        if (listing.item().pet().isPresent()) reasons.add("pet level not counted");
        if (listing.kind() == AuctionListing.Kind.BID) reasons.add("bid can rise");
        if (options.unknownStars()) reasons.add("star costs unknown");
        if (market.basis().equals("lowest")) reasons.add("no usual price yet");

        if (options.own()) {
            if (market.lowest() <= 0) return unknown("no lowest BIN");
            return result(price > market.lowest() ? Level.OVER : Level.FAIR, price, market.lowest(), "lowest", reasons);
        }
        boolean floor = price < market.npc();
        if (typical <= 0 && !floor) return unknown("no market price");
        if (floor || price * 100 <= typical * (100 - options.cheapPercent())) {
            double ref = floor ? market.npc() : typical;
            boolean steal = price * 100 <= Math.max(ref, typical) * (100 - 2 * options.cheapPercent());
            return result(steal ? Level.STEAL : Level.CHEAP, price, ref, floor ? "npc" : market.basis(), reasons);
        }

        double ceiling = Math.max(typical, market.lowest());
        String basis = ceiling > typical ? "lowest" : market.basis();
        if (options.upgrades() && upgraded(listing.item())) {
            double value = estimate.orElse(0) * listing.item().count();
            if (value > ceiling) {
                ceiling = value;
                basis = "estimate";
            }
        }
        if (price * 100 >= ceiling * (100 + options.overPercent())) {
            boolean far = price * 100 >= ceiling * (100 + 2 * options.overPercent());
            return result(far ? Level.FAR_OVER : Level.OVER, price, ceiling, basis, reasons);
        }
        return result(Level.FAIR, price, typical, market.basis(), reasons);
    }

    private static Verdict unknown(String reason) {
        return new Verdict(Level.UNKNOWN, 0, 0, "", true, reason);
    }

    private static Verdict result(Level level, long price, double reference, String basis, StringJoiner reasons) {
        return new Verdict(level, Math.round((price - reference) * 100 / reference), reference, basis,
                reasons.length() > 0, reasons.toString());
    }
}
