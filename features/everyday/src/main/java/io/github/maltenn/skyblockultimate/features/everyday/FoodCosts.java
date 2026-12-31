package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/** A quote covers all remaining uses, including the last, possibly capped, gain. */
record FoodCosts(LevelTasksRead.Food food, double total, boolean craft) {
    private static final double UNKNOWN = Double.POSITIVE_INFINITY;

    double perXp() {
        return total / food.task().left();
    }

    Element row() {
        String name = food.task().name();
        var count = Ui.value("×" + food.count());
        if (!Double.isFinite(total)) return Ui.columns(name, count, Ui.value("No price"), Ui.value(""));
        return Ui.columns(name, count, Ui.value((craft ? "Craft " : "") + coins(total)), Ui.value(coins(perXp())));
    }

    private static String coins(double coins) {
        return coins < 0.05 ? "<0.1" : Format.shortNumber(coins);
    }

    record Market(boolean bazaar, boolean auction) {
        static Market at(Prices prices, Instant now) {
            // Some price providers have no timestamp. Reject known stale data per source.
            return new Market(prices.bazaarUpdated().map(t -> t.isAfter(now.minusSeconds(3600))).orElse(true),
                    prices.lowestBinUpdated().map(t -> t.isAfter(now.minusSeconds(12 * 3600))).orElse(true));
        }

        List<FoodCosts> rank(Collection<LevelTasksRead.Food> foods, Prices prices, CraftCosts costs) {
            if (prices.valuation() != Valuation.MARKET || !bazaar && !auction) return List.of();
            var ranked = foods.stream().filter(food -> food.task().left() > 0)
                    .map(food -> price(food, prices, costs))
                    .sorted(Comparator.comparingDouble(FoodCosts::perXp).thenComparing(row -> row.food.task().name()))
                    .toList();
            return ranked.isEmpty() || !Double.isFinite(ranked.getFirst().total) ? List.of() : ranked;
        }

        private FoodCosts price(LevelTasksRead.Food food, Prices prices, CraftCosts costs) {
            String id = food.id();
            long count = food.count();
            double buy = bazaar ? bazaarTotal(prices, id, count) : UNKNOWN;
            if (auction) buy = Math.min(buy, positive(prices.usualBin(id).orElse(0) * count));
            // The graph's direct auction quote can be an outlier. Compare only production to our guarded buy.
            double make = UNKNOWN;
            if (bazaar && auction) {
                var quote = costs.quote(id);
                if (quote.isPresent() && quote.get().route() != CraftQuote.Route.CRAFT) {
                    // Several sell offers can make production cheaper than the first offer suggests.
                    quote = costs.production(id);
                }
                make = quote.filter(q -> q.route() == CraftQuote.Route.CRAFT)
                        .map(q -> positive(q.unitCost() * count)).orElse(UNKNOWN);
            }
            return new FoodCosts(food, Math.min(buy, make), make < buy);
        }

        private static double bazaarTotal(Prices prices, String id, long count) {
            if (count > 1) {
                var book = prices.bazaarBook(id);
                if (book.isPresent()) {
                    double total = 0;
                    long left = count;
                    for (var offer : book.get().sellOffers()) {
                        long take = Math.min(left, offer.amount());
                        total += take * offer.pricePerUnit();
                        left -= take;
                        if (left == 0) return positive(total);
                    }
                }
            }
            return positive(prices.bazaarBuy(id).orElse(0) * count);
        }

        private static double positive(double price) {
            return price > 0 && Double.isFinite(price) ? price : UNKNOWN;
        }
    }
}
