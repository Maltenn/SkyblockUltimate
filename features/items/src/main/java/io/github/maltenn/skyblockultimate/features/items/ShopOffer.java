package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.*;

/**
 * What a shop asks for an item in something else than coins, such as Bits or Brass, from the shipped recipes.
 *
 * @param price how many of the currency buy {@code amount} of the item
 * @param where the shop, or empty
 */
record ShopOffer(String currency, String name, long price, long amount, String where) {
    /** Currencies that are no items. Others with the same prefix are counters nobody pays with by that name. */
    private static final Map<String, String> NAMES = Map.ofEntries(
            Map.entry("SKYBLOCK_BIT", "Bits"), Map.entry("SKYBLOCK_COPPER", "Brass"), Map.entry("SKYBLOCK_MOTE", "Motes"),
            Map.entry("SKYBLOCK_PELT", "Pelts"), Map.entry("SKYBLOCK_PEST", "Pests"), Map.entry("SKYBLOCK_GEM", "Gems"),
            Map.entry("SKYBLOCK_NORTH_STAR", "North Stars"), Map.entry("SKYBLOCK_BINGO_POINT", "Bingo Points"),
            Map.entry("SKYBLOCK_BRONZE_MEDAL", "Bronze Medals"), Map.entry("SKYBLOCK_SILVER_MEDAL", "Silver Medals"),
            Map.entry("SKYBLOCK_GOLD_MEDAL", "Gold Medals"));
    static final Map<String, ValueKey<Long>> BALANCES = Map.of("SKYBLOCK_BIT", SkyblockValues.BITS,
            "SKYBLOCK_COPPER", SkyblockValues.BRASS, "SKYBLOCK_MOTE", SkyblockValues.MOTES,
            "SKYBLOCK_NORTH_STAR", SkyblockValues.NORTH_STARS, "SKYBLOCK_GEM", SkyblockValues.GEMS);

    /**
     * The cheapest offer. Empty when a shop takes coins, when an offer asks for more than one thing, and when shops
     * take different currencies: which one to spend is the player's choice.
     */
    static Optional<ShopOffer> find(Recipes recipes, Prices prices, String key) {
        ShopOffer best = null;
        for (var recipe : recipes.producing(key)) {
            if (recipe.kind() != RecipeKind.NPC_SHOP) continue;
            if (recipe.inputs().isEmpty()) return Optional.empty();
            if (recipe.coins() > 0 || recipe.inputs().size() > 1 || recipe.outputs().size() > 1) continue;
            var cost = recipe.inputs().getFirst();
            String name = NAMES.get(cost.key());
            if (name == null) {
                if (cost.key().startsWith("SKYBLOCK_")) continue;
                name = ShoppingListBook.name(prices, cost.key());
            }
            if (best != null && !best.currency.equals(cost.key())) return Optional.empty();
            var offer = new ShopOffer(cost.key(), name, cost.count(), recipe.outputs().getFirst().count(),
                    recipe.where().orElse("").replaceFirst(" \\((?:Rift )?NPC\\)$", ""));
            if (best == null || offer.each() < best.each()) best = offer;
        }
        return Optional.ofNullable(best);
    }

    static OptionalLong balance(Values values, String currency) {
        var key = BALANCES.get(currency);
        return key == null ? OptionalLong.empty()
                : values.get(key).map(OptionalLong::of).orElseGet(OptionalLong::empty);
    }

    private double each() { return (double) price / amount; }

    /** Shops sell whole lots. Too large a number stops at the largest one. */
    long cost(long units) {
        long lots = Math.ceilDiv(units, amount);
        return lots > Long.MAX_VALUE / price ? Long.MAX_VALUE : lots * price;
    }

    static long add(long a, long b) { return a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b; }

    String text(long units) { return ShoppingListCard.count(cost(units)) + " " + name; }
}
