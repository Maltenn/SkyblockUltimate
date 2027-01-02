package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.DraconicAltar;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.util.Map;
import java.util.OptionalDouble;

/**
 * What the Draconic Altar gives for a piece, before it is gone.
 *
 * @param net the essence at its price less what the piece sells for, empty while a price is missing
 * @param bonus what one sacrifice adds on average through the bonus loot, empty where its odds are unknown
 */
record AltarEstimate(long essence, OptionalDouble net, OptionalDouble bonus) {
    // Bonus odds from the Hypixel SkyBlock Wiki, Draconic Altar.
    private static final double CHANCE = 0.45;

    /** Empty for anything the altar is not known to take. */
    static AltarEstimate of(SkyblockItem item, OptionalDouble own, Prices prices, SaleFees fees) {
        long essence = DraconicAltar.essence(item.id());
        if (essence == 0) return null;
        // What the altar gave you for this very piece is better than any table.
        if (own.isPresent()) essence = Math.round(own.getAsDouble());
        double proceeds = DraconicAltar.proceeds(essence, prices, fees);
        var sale = prices.worth(item);
        // A recombobulated or starred piece gives the same essence, but its copies cost more than plain ones.
        var like = prices.valuation() == Valuation.NPC ? OptionalDouble.empty() : prices.usualBin(prices.upgradedKey(item));
        if (like.orElse(0) > sale.orElse(0)) sale = like;
        var net = proceeds > 0 && sale.isPresent()
                ? OptionalDouble.of(proceeds - sale.getAsDouble()) : OptionalDouble.empty();
        return new AltarEstimate(essence, net, bonus(item.id(), prices));
    }

    private static OptionalDouble bonus(String id, Prices prices) {
        String kind = DraconicAltar.kind(id);
        boolean sword = id.equals("ASPECT_OF_THE_DRAGON");
        if (kind == null && !sword) return OptionalDouble.empty();
        double total = 0;
        var loot = sword
                ? Map.of("SUPERIOR_FRAGMENT", .80 * 12.5, "RITUAL_RESIDUE", .11, "SUMMONING_EYE", .047,
                        "DRAGON_CLAW", .024, "DRAGON_HORN", .024)
                : Map.of(kind + "_FRAGMENT", .82 * 17.5, "RITUAL_RESIDUE", .11, "SUMMONING_EYE", .048, "DRAGON_HORN", .024);
        for (var drop : loot.entrySet()) {
            var price = prices.worthOf(drop.getKey());
            if (price.isEmpty()) return OptionalDouble.empty();
            total += drop.getValue() * price.getAsDouble();
        }
        return OptionalDouble.of(total * CHANCE);
    }

    OptionalDouble average() {
        return net.isPresent() && bonus.isPresent()
                ? OptionalDouble.of(net.getAsDouble() + bonus.getAsDouble()) : OptionalDouble.empty();
    }
}
