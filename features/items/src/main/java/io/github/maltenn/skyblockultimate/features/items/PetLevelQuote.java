package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.PetLeveling;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.OptionalLong;

record PetLevelQuote(String key, int fromLevel, int toLevel, double xp, OptionalDouble buy,
                     OptionalDouble lowest, OptionalDouble median, OptionalLong net, OptionalLong gain,
                     OptionalDouble coinsPerXp, boolean rough) {
    static PetLevelQuote step(String type, Rarity tier, int from, int to, Prices prices, double multiplier) {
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
                    OptionalDouble.empty(), OptionalDouble.empty(), 1, true, false, "exact", 0).net();
            if (proceeds > 0) net = OptionalLong.of(proceeds);
        }
        var gain = net.isPresent() && buy.isPresent()
                ? OptionalLong.of(net.getAsLong() - Math.round(buy.getAsDouble())) : OptionalLong.empty();
        var curve = new PetLeveling(type, tier);
        double xp = multiplier > 0 ? (curve.totalFor(to) - curve.totalFor(from)) / multiplier : 0;
        double rate = xp > 0 ? gain.orElse(0) / xp : Double.NaN;
        return new PetLevelQuote(key, from, to, xp, buy, lowest, median, net, gain,
                gain.isPresent() && Double.isFinite(rate) ? OptionalDouble.of(rate) : OptionalDouble.empty(),
                median.isEmpty());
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
