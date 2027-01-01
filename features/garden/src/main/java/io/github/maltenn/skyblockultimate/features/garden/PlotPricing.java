package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.features.garden.PlotCostTable.Group;
import io.github.maltenn.skyblockultimate.features.garden.PlotSheet.Cost;
import io.github.maltenn.skyblockultimate.features.garden.PlotSheet.Entry;
import java.util.Comparator;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;

record PlotPricing(String source, OptionalDouble compost, OptionalDouble bundle,
                   String bundleSource, OptionalDouble own) {
    record Quote(OptionalDouble coins, OptionalDouble made, String source, boolean fallback) {}
    record Next(Group group, long compost, OptionalDouble coins) {}
    record Plan(Optional<Next> next, OptionalLong remaining, OptionalDouble coins,
                OptionalDouble made, boolean estimated) {}

    static PlotPricing read(Prices prices, String source, OptionalDouble own) {
        // Compost cannot be bought there: the plots cost Compost, no coins.
        if (prices.valuation() == Valuation.NPC) {
            return new PlotPricing(source, OptionalDouble.empty(), OptionalDouble.empty(), "fallback", valid(own));
        }
        var plain = price(prices, source, "COMPOST");
        // The id of a Compost Bundle. Source: Hypixel's item list, the Bazaar sells it.
        var direct = price(prices, source, "ENCHANTED_COMPOST");
        String kind = source;
        if (direct.isEmpty()) {
            direct = valid(prices.lowestBin("ENCHANTED_COMPOST"));
            kind = direct.isPresent() ? "BIN" : "fallback";
        }
        return new PlotPricing(source, plain, direct.isPresent() ? direct : times(plain, PlotCostTable.BUNDLE),
                kind, valid(own));
    }

    private static OptionalDouble price(Prices prices, String source, String id) {
        return valid(source.equals("order") ? prices.bazaarSell(id) : prices.bazaarBuy(id));
    }

    private static OptionalDouble valid(OptionalDouble price) {
        double n = price.orElse(0);
        return n > 0 && Double.isFinite(n) ? price : OptionalDouble.empty();
    }

    private static OptionalDouble times(OptionalDouble price, long amount) {
        return valid(OptionalDouble.of(price.orElse(0) * amount));
    }

    Quote quote(Cost cost) {
        boolean bundles = cost.item().equals("Compost Bundle");
        boolean fallback = bundles && bundleSource.equals("fallback");
        var coins = cost.compost().isEmpty() ? OptionalDouble.empty()
                : times(bundles ? bundle : compost, cost.amount());
        return new Quote(coins, times(own, cost.compost().orElse(0)),
                bundles && !fallback ? bundleSource : source, fallback);
    }

    // Every button in a group offers the SAME purchase. Replace only the first step.
    Plan plan(PlotSheet sheet) {
        Next best = null;
        long units = 0;
        double coins = 0;
        var locked = sheet.locked();
        var differences = sheet.mismatches();
        for (Group group : Group.values()) {
            int owned = sheet.owned(group);
            // During a menu refresh a changed button may arrive before its siblings.
            var first = locked.stream().filter(e -> e.group() == group)
                    .min(Comparator.comparing((Entry e) -> !differences.contains(e)).thenComparingInt(Entry::slot));
            if (first.isEmpty()) continue;
            var cost = first.get().cost();
            if (cost.isEmpty() || cost.get().compost().isEmpty()) {
                return new Plan(Optional.empty(), OptionalLong.empty(), OptionalDouble.empty(),
                        OptionalDouble.empty(), true);
            }
            long current = cost.get().compost().getAsLong();
            var price = quote(cost.get()).coins();
            if (best == null || current < best.compost()) best = new Next(group, current, price);
            units += current + PlotCostTable.remaining(group, owned + 1);
            coins += price.orElse(Double.NaN);
            for (int i = owned + 1; i < group.costs.size(); i++) {
                coins += quote(Cost.table(group.costs.get(i))).coins().orElse(Double.NaN);
            }
        }
        return new Plan(Optional.ofNullable(best), OptionalLong.of(units), valid(OptionalDouble.of(coins)),
                times(own, units), !differences.isEmpty());
    }
}
