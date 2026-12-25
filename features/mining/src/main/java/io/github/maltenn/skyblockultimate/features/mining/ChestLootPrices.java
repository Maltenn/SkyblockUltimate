package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.Optional;

/** What a treasure chest names, sorted into the lines of the card and priced one by one. */
final class ChestLootPrices {
    static final String PARTS = "Robot parts", EGGS = "Goblin Eggs", STONE = "Enchanted Hard Stone";

    private ChestLootPrices() {}

    /** The line this item counts under: gems by kind whatever their quality, then parts, eggs, or its own name. */
    static String group(String name) {
        var gem = Gem.parse(name);
        if (gem.isPresent()) return gem.get().type().label();
        if (NucleusCosts.PARTS.contains(name)) return PARTS;
        return name.endsWith("Goblin Egg") ? EGGS : name;
    }

    /** What one sells for now, 0 when that is unknown. */
    static double price(Prices prices, String name) {
        return id(prices, name).map(id -> CorpseLedger.price(prices, id)).orElse(0.0);
    }

    private static Optional<String> id(Prices prices, String name) {
        var gem = Gem.parse(name);
        if (gem.isPresent()) return Optional.of(Gem.id(gem.get().tier(), gem.get().type()));
        // Essence is not in Hypixel's item list.
        return switch (name) {
            case "Gold Essence" -> Optional.of("ESSENCE_GOLD");
            case STONE -> Optional.of("ENCHANTED_HARD_STONE");
            case "Diamond Essence" -> Optional.of("ESSENCE_DIAMOND");
            default -> CorpseLedger.priceId(prices, name);
        };
    }
}
