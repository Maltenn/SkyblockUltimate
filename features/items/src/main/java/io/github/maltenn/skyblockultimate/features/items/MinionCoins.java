package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.util.OptionalDouble;

/** What one item of a minion brings the way the player sells, the same on the minion's own card and in the planner. */
final class MinionCoins {
    private MinionCoins() {}

    /** @param source the setting {@code items.minion_storage.price} */
    static boolean npc(Prices prices, String source) {
        return source.equals("npc") || source.equals("auto") && prices.valuation() == Valuation.NPC;
    }

    /** @param fees come off, null for the price before them */
    static OptionalDouble of(Prices prices, String source, String id, SaleFees fees) {
        if (npc(prices, source)) {
            var npc = prices.npcSell(id);
            return npc.orElse(0) > 0 ? npc : OptionalDouble.empty();
        }
        var price = MinionPrice.of(prices, id, source.equals("bazaar_buy"));
        if (price == null) return OptionalDouble.empty();
        return OptionalDouble.of(fees != null ? price.after(fees) : price.coins());
    }
}
