package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.features.items.ReforgeTable.Reforge;
import java.util.*;

final class ReforgeAdvice {
    private ReforgeAdvice() {}

    record Option(Reforge reforge, double score, double gain, Map<String, Double> diff,
                  OptionalDouble cost, List<String> needs, boolean allowed) {}

    static String autoFocus(Set<String> types) {
        if (types.contains("sword")) return "damage";
        if (types.contains("pickaxe")) return "mining_fortune";
        if (types.contains("axe")) return "foraging_fortune";
        if (types.contains("hoe") || types.contains("vacuum")) return "farming_fortune";
        if (types.contains("rod")) return "sea_creature_chance";
        return "damage";
    }

    static String focus(SkyblockItem item, String selected) {
        return selected.equals("auto") ? autoFocus(ReforgeTable.classes(item)) : selected;
    }

    static Optional<Reforge> current(SkyblockItem item) {
        return item.reforge().flatMap(modifier -> ReforgeFees.load().modifier(modifier)
                .flatMap(fee -> ReforgeTable.byModifier(fee.reforge())).or(() -> ReforgeTable.byModifier(modifier)));
    }

    static OptionalDouble price(Reforge row, Prices prices) {
        var id = row.stone().flatMap(prices::idForName)
                .or(() -> ReforgeFees.load().reforge(row.name()).map(ReforgeFees.Fee::stoneId));
        if (id.isEmpty()) return OptionalDouble.empty();
        var buy = prices.bazaarBuy(id.get());
        return buy.isPresent() ? buy : prices.lowestBin(id.get());
    }

    private static OptionalDouble cost(Reforge row, Rarity rarity, Prices prices) {
        if (row.stone().isEmpty()) return OptionalDouble.of(ReforgeTable.rollCost(rarity));
        var fee = row.applyCost().get(ReforgeTable.tier(rarity));
        var price = price(row, prices);
        return fee == null || price.isEmpty() ? OptionalDouble.empty() : OptionalDouble.of(fee + price.getAsDouble());
    }

    static List<Option> rank(SkyblockItem item, String selected, Prices prices, boolean stonesOnly, boolean basicOnly) {
        return rank(item, selected, prices, OptionalLong.empty()).stream()
                .filter(o -> !stonesOnly || o.reforge.stone().isPresent())
                .filter(o -> !basicOnly || o.reforge.stone().isEmpty()).toList();
    }

    static List<Option> rank(SkyblockItem item, String selected, Prices prices, OptionalLong mining) {
        var rows = ReforgeTable.valid(item);
        if (rows.isEmpty()) return List.of();
        var rarity = item.rarity().orElseThrow();
        var old = current(item).flatMap(r -> ReforgeTable.stats(r, rarity)).orElse(Map.of());
        var keys = switch (focus(item, selected)) {
            case "damage" -> List.of("strength", "crit_damage");
            case "ehp" -> List.of("health", "defense");
            default -> List.of(focus(item, selected));
        };
        boolean rod = selected.equals("auto") && item.type().endsWith("FISHING ROD");
        var options = new ArrayList<Option>();
        for (var row : rows) {
            var stats = ReforgeTable.stats(row, rarity);
            var needs = new ArrayList<String>();
            if (stats.isEmpty()) {
                needs.add(rarity == Rarity.DIVINE ? "no stats at Divine" : "Requires " +
                        String.join("/", row.stats().keySet().stream().sorted().map(Rarity::display).toList()));
            }
            boolean blocked = row.mining().isPresent() && mining.orElse(Long.MAX_VALUE) < row.mining().getAsInt();
            row.mining().ifPresent(n -> needs.add("Mining " + n + (blocked ? " required" : "")));
            if (row.modifier().equals("salty")) needs.add("Fishing 2");
            needs.add(row.stone().isPresent() ? "stone" : "Blacksmith");
            double score = 0, gain = 0;
            var diff = new LinkedHashMap<String, Double>();
            for (String key : keys) {
                double value = stats.orElse(Map.of()).getOrDefault(key, 0.0);
                double delta = value - old.getOrDefault(key, 0.0);
                score += value;
                gain += delta;
                if (delta != 0) diff.put(key, delta);
            }
            options.add(new Option(row, score, gain, Collections.unmodifiableMap(diff), cost(row, rarity, prices),
                    List.copyOf(needs), stats.isPresent() && !blocked));
        }
        options.sort(Comparator.comparing(Option::allowed).reversed()
                .thenComparing(Comparator.comparingDouble(Option::score).reversed())
                .thenComparingDouble(o -> rod ? -ReforgeTable.stats(o.reforge, rarity).orElse(Map.of())
                        .getOrDefault("fishing_speed", 0.0) : 0)
                .thenComparingDouble(o -> o.cost.orElse(Double.POSITIVE_INFINITY))
                .thenComparing(o -> o.reforge.name()));
        return List.copyOf(options);
    }

    static OptionalDouble expectedRolls(SkyblockItem item, Reforge target) {
        if (target.stone().isPresent()) return OptionalDouble.empty();
        var basics = ReforgeTable.valid(item).stream().filter(r -> r.stone().isEmpty()
                && ReforgeTable.stats(r, item.rarity().orElseThrow()).isPresent()).toList();
        return basics.contains(target) ? OptionalDouble.of(basics.size()) : OptionalDouble.empty();
    }
}
