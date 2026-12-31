package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;

/**
 * What the Draconic Altar gives for a piece, before it is gone.
 *
 * @param net the essence at its price less what the piece sells for, empty while a price is missing
 * @param bonus what one sacrifice adds on average through the bonus loot, empty where its odds are unknown
 */
record AltarEstimate(long essence, OptionalDouble net, OptionalDouble bonus) {
    // Amounts and bonus odds: Hypixel SkyBlock Wiki, Draconic Altar (docs/game/guides/dragons-and-the-end.md).
    // UNVERIFIED, no reference mod holds them. Live lines seen by SkyHanni agree for Ender pieces (3) and dragon helmets (25).
    private static final Map<String, Integer> PIECES = Map.of("HELMET", 25, "CHESTPLATE", 40, "LEGGINGS", 35, "BOOTS", 20);
    private static final Set<String> KINDS = Set.of("OLD", "WISE", "YOUNG", "STRONG", "UNSTABLE", "PROTECTOR",
            "SUPERIOR", "HOLY");
    private static final Set<String> SMALL = Set.of("END_HELMET", "END_CHESTPLATE", "END_LEGGINGS", "END_BOOTS",
            "ENDER_NECKLACE", "ENDER_CLOAK", "ENDER_BELT", "ENDER_GAUNTLET", "ENDER_MONOCLE", "END_STONE_BOW",
            "OBSIDIAN_CHESTPLATE");
    private static final double CHANCE = 0.45;

    static long essence(String id) {
        if (SMALL.contains(id)) return 3;
        if (id.equals("ASPECT_OF_THE_DRAGON")) return 60;
        String kind = kind(id);
        if (kind == null) return 0;
        int amount = PIECES.get(id.substring(id.lastIndexOf('_') + 1));
        return switch (kind) {
            case "SUPERIOR" -> amount * 2;
            case "HOLY" -> amount + 10;
            default -> amount;
        };
    }

    private static String kind(String id) {
        int split = id.indexOf("_DRAGON_");
        if (split < 0 || !KINDS.contains(id.substring(0, split)) || !PIECES.containsKey(id.substring(split + 8)))
            return null;
        return id.substring(0, split);
    }

    /** Empty for anything the altar is not known to take. */
    static AltarEstimate of(SkyblockItem item, OptionalDouble own, Prices prices) {
        long essence = essence(item.id());
        if (essence == 0) return null;
        // What the altar gave you for this very piece is better than any table.
        if (own.isPresent()) essence = Math.round(own.getAsDouble());
        var unit = prices.worthOf("ESSENCE_DRAGON");
        var sale = prices.worth(item);
        // A recombobulated or starred piece gives the same essence, but its copies cost more than plain ones.
        var like = prices.valuation() == Valuation.NPC ? OptionalDouble.empty() : prices.usualBin(prices.upgradedKey(item));
        if (like.orElse(0) > sale.orElse(0)) sale = like;
        var net = unit.isPresent() && sale.isPresent()
                ? OptionalDouble.of(essence * unit.getAsDouble() - sale.getAsDouble()) : OptionalDouble.empty();
        return new AltarEstimate(essence, net, bonus(item.id(), prices));
    }

    private static OptionalDouble bonus(String id, Prices prices) {
        String kind = kind(id);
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
