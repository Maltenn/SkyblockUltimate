package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import java.util.Optional;

/** @param shop what a shop asks in another currency, when coins do not buy it */
record ShoppingListPrice(Route route, double instant, double order, boolean approximate, Optional<ShopOffer> shop) {
    enum Route { BAZAAR, AUCTION, SHOP, FORGE, GATHER }

    double unit(boolean orders) {
        return orders ? order : instant;
    }

    static ShoppingListPrice read(Prices prices, Recipes recipes, String key) {
        double buy = valid(prices.bazaarBuy(key).orElse(-1));
        double bid = prices.bazaarBook(key).stream().flatMap(b -> b.buyOrders().stream())
                .mapToDouble(level -> valid(level.pricePerUnit())).max().orElse(-1);
        double sell = valid(prices.bazaarSell(key).orElse(-1));
        Route route;
        double order;
        if (buy > 0 || bid > 0 || sell > 0) {
            route = Route.BAZAAR;
            order = bid > 0 ? bid + 0.1 : sell > 0 ? sell + 0.1 : buy;
        } else {
            double bin = prices.purchaseBin(key).orElse(-1);
            if (bin > 0) {
                route = Route.AUCTION;
                buy = bin;
            } else {
                route = recipes.producing(key).stream().anyMatch(r -> r.kind() == RecipeKind.FORGE)
                        ? Route.FORGE : Route.GATHER;
            }
            order = buy;
        }
        boolean npc = prices.valuation() == Valuation.NPC;
        var shop = npc || route == Route.GATHER ? ShopOffer.find(recipes, prices, key) : Optional.<ShopOffer>empty();
        if (npc) return new ShoppingListPrice(route, -1, -1, false, shop);
        return new ShoppingListPrice(route, buy, order, route == Route.BAZAAR && bid < 0, shop);
    }

    /** A coin-only shop is a fallback for a locked recipe without a market quote. */
    ShoppingListPrice withShop(Recipes recipes, String key, boolean orders) {
        if (unit(orders) > 0) return this;
        double best = Double.POSITIVE_INFINITY;
        for (var r : recipes.producing(key)) {
            if (r.kind() != RecipeKind.NPC_SHOP || !r.inputs().isEmpty() || r.coins() <= 0 || r.outputs().size() != 1) continue;
            best = Math.min(best, (double) r.coins() / r.outputs().getFirst().count());
        }
        return Double.isFinite(best) ? new ShoppingListPrice(Route.SHOP, best, best, false, Optional.empty()) : this;
    }

    private static double valid(double value) {
        return value > 0 && Double.isFinite(value) ? value : -1;
    }
}
