package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.util.OptionalDouble;
import java.util.Set;

/**
 * The cheapest way to one pet of an exact rarity: your own spare copy, the auction house, or a lower
 * rarity upgraded by Kat, as often as that pays.
 *
 * @param coins still to pay, empty when no way has a known price
 * @param kat how many Kat upgrades the way takes
 */
record PetRoute(OptionalDouble coins, int kat, boolean owned) {
    /** Since patch 0.28 Kat takes Andesite Chunks for the Rock. The catalogue still has the old coins. */
    private static final Set<String> OUTDATED = Set.of("ROCK;");
    private static final PetRoute UNKNOWN = new PetRoute(OptionalDouble.empty(), 0, false);

    static PetRoute find(String type, Rarity tier, Set<String> spare, Prices prices, Recipes recipes) {
        return find(type + ";" + tier.ordinal(), type + ";", spare, prices, recipes, 0);
    }

    private static PetRoute find(String key, String type, Set<String> spare, Prices prices, Recipes recipes, int depth) {
        if (spare.contains(key)) return new PetRoute(OptionalDouble.of(0), 0, true);
        // The other rarities cannot loop, but a remote recipe file could.
        if (depth > 5) return UNKNOWN;
        boolean market = prices.valuation() != Valuation.NPC;
        var best = market ? new PetRoute(prices.lowestBin(key), 0, false) : UNKNOWN;
        if (OUTDATED.contains(type)) return best;
        for (var recipe : recipes.producing(key)) {
            if (recipe.kind() != RecipeKind.KAT_UPGRADE) continue;
            var next = upgrade(recipe, type, spare, prices, recipes, depth, market);
            if (next.coins.isPresent() && (best.coins.isEmpty()
                    || next.coins.getAsDouble() < best.coins.getAsDouble())) best = next;
        }
        return best;
    }

    private static PetRoute upgrade(Recipe recipe, String type, Set<String> spare, Prices prices, Recipes recipes,
                                    int depth, boolean market) {
        double coins = recipe.coins();
        int kat = 1;
        boolean owned = false;
        for (var input : recipe.inputs()) {
            OptionalDouble price;
            if (input.key().startsWith(type)) {
                var lower = find(input.key(), type, spare, prices, recipes, depth + 1);
                price = lower.coins;
                kat += lower.kat;
                owned = lower.owned;
            } else {
                price = !market ? OptionalDouble.empty() : prices.bazaarBuy(input.key()).isPresent()
                        ? prices.bazaarBuy(input.key()) : prices.lowestBin(input.key());
            }
            if (price.isEmpty()) return UNKNOWN;
            coins += price.getAsDouble() * input.count();
        }
        return new PetRoute(OptionalDouble.of(coins), kat, owned);
    }

    /** Nothing left to pay or to upgrade. */
    boolean ready() {
        return owned && kat == 0;
    }
}
