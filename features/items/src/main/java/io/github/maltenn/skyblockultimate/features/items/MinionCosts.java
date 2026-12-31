package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.OptionalDouble;

final class MinionCosts {
    private MinionCosts() {}

    /** The remaining materials a minion's own menu named. */
    record Requirement(String minion, int tier, String itemId, String itemName, long remaining) {}

    static OptionalDouble cost(String itemId, long amount, Prices prices, String source) {
        if (amount == 0) return OptionalDouble.of(0);
        if (itemId.isBlank() || amount < 0) return OptionalDouble.empty();
        var unit = switch (source) {
            case "buy_order" -> prices.bazaarSell(itemId);
            case "bin" -> OptionalDouble.empty();
            default -> prices.bazaarBuy(itemId);
        };
        if (unit.isEmpty()) unit = CraftCost.typical(prices, itemId);
        double coins = unit.orElse(0) * amount;
        return coins > 0 && Double.isFinite(coins) ? OptionalDouble.of(coins) : OptionalDouble.empty();
    }
}
