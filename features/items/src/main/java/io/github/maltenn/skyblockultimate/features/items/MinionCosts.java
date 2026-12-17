package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

final class MinionCosts {
    private MinionCosts() {}

    record Requirement(String minion, int tier, String itemId, String itemName, long remaining, long seenAtMillis) {
        OptionalDouble cost(Prices prices, String source) {
            String id = itemId.isEmpty() ? prices.idForName(itemName).orElse("") : itemId;
            return MinionCosts.cost(id, remaining, prices, source);
        }
    }

    record Quote(Requirement requirement, OptionalDouble coins) {}

    static OptionalDouble cost(String itemId, long amount, Prices prices, String source) {
        if (amount == 0) return OptionalDouble.of(0);
        if (itemId.isBlank() || amount < 0) return OptionalDouble.empty();
        var unit = switch (source) {
            case "buy_order" -> prices.bazaarSell(itemId);
            case "bin" -> OptionalDouble.empty();
            default -> prices.bazaarBuy(itemId);
        };
        if (unit.isEmpty()) unit = prices.lowestBin(itemId);
        double coins = unit.orElse(0) * amount;
        return coins > 0 && Double.isFinite(coins) ? OptionalDouble.of(coins) : OptionalDouble.empty();
    }

    static List<Quote> rank(Map<String, Requirement> learned, Map<String, Integer> nextTier,
                            Prices prices, String source, int rows) {
        return learned.values().stream().limit(128)
                .filter(r -> r.tier < 12 && r.tier == nextTier.getOrDefault(r.minion, 0))
                .map(r -> new Quote(r, r.cost(prices, source)))
                .sorted(Comparator.comparingDouble((Quote q) -> q.coins.orElse(Double.POSITIVE_INFINITY))
                        .thenComparing(q -> q.requirement.minion))
                .limit(rows).toList();
    }
}
