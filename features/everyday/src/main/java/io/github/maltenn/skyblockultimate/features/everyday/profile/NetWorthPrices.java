package io.github.maltenn.skyblockultimate.features.everyday.profile;

import io.github.maltenn.skyblockultimate.api.price.*;
import java.util.*;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;

final class NetWorthPrices implements NetWorth.Pricer {
    private final Prices prices;
    private final Map<String, OptionalDouble> cache = new HashMap<>();
    private String mode;
    private boolean include = true;

    void includeUpgrades(boolean enabled) { include = enabled; }

    @Override public boolean upgrades() { return include && !"npc".equals(mode); }

    NetWorthPrices(Prices prices) { this.prices = prices; }

    void reset(String choice, String profile) {
        boolean restricted = List.of("ironman", "stranded", "bingo").contains(profile.toLowerCase(Locale.ROOT));
        mode = restricted || prices.valuation() == Valuation.NPC ? "npc" : choice;
        cache.clear();
    }

    String label() {
        return switch (mode) {
            case "npc" -> "NPC prices";
            case "instant_sell" -> "Instant sell prices";
            case "sell_order" -> "Sell order prices";
            case "lowest_bin" -> "Lowest BIN prices";
            default -> "Market prices";
        };
    }

    void observe(String key, SkyblockItem item) {
        if ("auto".equals(mode) || "npc".equals(mode) && prices.valuation() == Valuation.NPC) {
            if (!cache.containsKey(key)) cache.put(key, prices.worth(item));
        }
    }

    public OptionalDouble price(NetWorth.Stack stack) {
        String key = stack.key();
        if (key.isEmpty() && stack.name() != null) {
            return cache.computeIfAbsent("name:" + stack.name(), ignored -> prices.idForName(stack.name())
                    .map(this::lookup).orElse(OptionalDouble.empty()));
        }
        var known = cache.get(key);
        if (known == null) {
            known = lookup(key);
            cache.put(key, known);
        }
        return known;
    }

    private OptionalDouble lookup(String key) {
        if (key.isEmpty()) return OptionalDouble.empty();
        return switch (mode) {
            case "npc" -> prices.valuation() == Valuation.NPC ? prices.worthOf(key) : prices.npcSell(key);
            case "instant_sell" -> {
                var price = prices.bazaarSell(key);
                if (price.isEmpty()) price = prices.usualBin(prices.exactKey(key));
                yield price.isPresent() ? price : prices.npcSell(key);
            }
            case "sell_order" -> {
                var price = prices.bazaarBuy(key);
                yield price.isPresent() ? price : prices.usualBin(prices.exactKey(key));
            }
            case "lowest_bin" -> {
                var price = prices.lowestBin(prices.exactKey(key));
                yield price.isPresent() ? price : prices.bazaarSell(key);
            }
            default -> prices.worthOf(key);
        };
    }
}
