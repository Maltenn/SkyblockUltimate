package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.time.Instant;
import java.util.*;

final class EnchantPrices {
    private final Prices prices;
    private final Map<String, OptionalInt> tops = new HashMap<>();
    private Optional<Instant> updated = Optional.empty();

    EnchantPrices(Prices prices) {
        this.prices = prices;
    }

    boolean refresh() {
        var current = prices.bazaarUpdated();
        if (updated.equals(current)) return false;
        updated = current;
        tops.clear();
        return true;
    }

    OptionalInt top(String id) {
        return tops.computeIfAbsent(id, key -> {
            for (int level = 10; level >= 1; level--) {
                if (book(key, level).isPresent()) return OptionalInt.of(level);
            }
            return OptionalInt.empty();
        });
    }

    OptionalDouble book(String id, int level) {
        String key = "ENCHANTMENT_" + id.toUpperCase(Locale.ROOT) + "_" + level;
        var buy = prices.bazaarBuy(key);
        return buy.isPresent() ? buy : prices.bazaarSell(key);
    }
}
