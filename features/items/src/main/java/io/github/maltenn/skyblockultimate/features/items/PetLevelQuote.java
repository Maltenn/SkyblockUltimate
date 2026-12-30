package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.PetLeveling;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.OptionalLong;

record PetLevelQuote(String key, int fromLevel, int toLevel, double xp, OptionalDouble buy,
                     OptionalDouble lowest, OptionalDouble median, OptionalLong net, OptionalLong gain,
                     OptionalDouble coinsPerXp, boolean rough) {
    /** Without prices where nobody can trade, as on Ironman: there is no profit in a pet there. */
    static PetLevelQuote step(String type, Rarity tier, int from, int to, Prices prices, double claim) {
        if (prices.valuation() == Valuation.NPC) {
            var curve = new PetLeveling(type, tier);
            var none = OptionalDouble.empty();
            return new PetLevelQuote(type + ";" + tier.ordinal() + "+" + to, from, to,
                    curve.totalFor(to) - curve.totalFor(from), none, none, none, OptionalLong.empty(),
                    OptionalLong.empty(), none, true);
        }
        String base = type + ";" + tier.ordinal();
        String start = from == 1 ? base : base + "+" + from;
        OptionalDouble buy = valid(prices.lowestBin(start));
        if (from != 1 || buy.isEmpty()) buy = basis(buy, valid(prices.averageBin(start, 1)));
        String key = base + "+" + to;
        var lowest = valid(prices.lowestBin(key));
        var median = valid(prices.averageBin(key, 1));
        var sale = basis(lowest, median);
        var net = OptionalLong.empty();
        if (sale.isPresent()) {
            // Cancel the listing helper's one-coin undercut.
            long proceeds = ListingQuote.quote(OptionalDouble.of(Math.round(sale.getAsDouble()) + 1.0),
                    OptionalDouble.empty(), OptionalDouble.empty(), 1, true, false, "exact", 0, claim).net();
            if (proceeds > 0) net = OptionalLong.of(proceeds);
        }
        var gain = net.isPresent() && buy.isPresent()
                ? OptionalLong.of(net.getAsLong() - Math.round(buy.getAsDouble())) : OptionalLong.empty();
        var curve = new PetLeveling(type, tier);
        double xp = curve.totalFor(to) - curve.totalFor(from);
        double rate = xp > 0 ? gain.orElse(0) / xp : Double.NaN;
        return new PetLevelQuote(key, from, to, xp, buy, lowest, median, net, gain,
                gain.isPresent() && Double.isFinite(rate) ? OptionalDouble.of(rate) : OptionalDouble.empty(),
                median.isEmpty());
    }

    /** What a buyer pays per XP at today's asking prices, before any seller fees. */
    static OptionalDouble offerRate(String type, Rarity tier, Prices prices) {
        if (prices.valuation() == Valuation.NPC) return OptionalDouble.empty();
        String key = type + ";" + tier.ordinal();
        double start = valid(prices.lowestBin(key)).orElse(0);
        double end = valid(prices.lowestBin(key + "+100")).orElse(0);
        if (start == 0 || end <= start) return OptionalDouble.empty();
        var curve = new PetLeveling(type, tier);
        double xp = curve.totalFor(100) - curve.totalFor(1);
        return xp > 0 ? OptionalDouble.of((end - start) / xp) : OptionalDouble.empty();
    }

    private static OptionalDouble valid(OptionalDouble price) {
        return price.orElse(0) > 0 && Double.isFinite(price.getAsDouble()) ? price : OptionalDouble.empty();
    }

    private static OptionalDouble basis(OptionalDouble live, OptionalDouble history) {
        return live.orElse(Double.POSITIVE_INFINITY) < history.orElse(Double.POSITIVE_INFINITY) ? live : history;
    }

    double sale() {
        return basis(lowest, median).orElseThrow();
    }

    static String perXp(double value) {
        if (value != 0 && Math.abs(value) < 0.01) return value < 0 ? "-<0.01" : "<0.01";
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
