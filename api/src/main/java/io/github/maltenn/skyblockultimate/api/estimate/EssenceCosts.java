package io.github.maltenn.skyblockultimate.api.estimate;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.UpgradeCost;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

/** Ingredient totals and known coin subtotals for a single upgrade path. */
@Experimental
public final class EssenceCosts {
    private static final List<String> MASTER = List.of("FIRST", "SECOND", "THIRD", "FOURTH", "FIFTH");

    private EssenceCosts() {}

    @Experimental
    public record Quote(double coins, boolean unknown) {
        public String display() {
            return unknown && coins == 0 ? "no price" : EstimateFormat.coins(coins) + (unknown ? "+" : "");
        }
    }

    /** Show the five ordinary stars first, then the master progression. */
    public static List<List<UpgradeCost>> levels(SkyblockItem item, ItemUpgrades upgrades) {
        var levels = upgrades.starCosts(item.id());
        if (levels.size() != 5 || item.stars() < 5 || !item.isDungeonItem()) {
            return levels;
        }
        var extended = new java.util.ArrayList<>(levels);
        for (String ordinal : MASTER) {
            extended.add(List.of(new UpgradeCost(UpgradeCost.Kind.ITEM, ordinal + "_MASTER_STAR", 1)));
        }
        return extended;
    }

    public static Quote invested(SkyblockItem item, ItemUpgrades upgrades, Prices prices) {
        if (upgrades == null) {
            return new Quote(0, false);
        }
        String id = item.id();
        var levels = levels(item, upgrades);
        int n = Math.clamp(item.stars(), 0, levels.size());
        var previous = upgrades.previousTier(id);
        if (previous.isEmpty() && n == 0) {
            return new Quote(0, false);
        }
        var costs = new java.util.ArrayList<>(levels.subList(0, n));
        if (previous.isPresent()) {
            var seen = new HashSet<String>();
            seen.add(id);
            while (previous.isPresent() && seen.add(previous.get())) {
                id = previous.get();
                costs.addAll(upgrades.starCosts(id));
                costs.add(upgrades.prestige(id).map(p -> p.costs()).orElse(List.of()));
                previous = upgrades.previousTier(id);
            }
        }
        return quote(costs, prices, false);
    }

    public static Map<String, Long> totals(List<List<UpgradeCost>> rows) {
        Map<String, Long> totals = new LinkedHashMap<>();
        for (var row : rows) {
            for (UpgradeCost cost : row) {
                totals.merge(cost.id(), (long) cost.amount(), Long::sum);
            }
        }
        return totals;
    }

    public static Quote quote(List<List<UpgradeCost>> rows, Prices prices, boolean buying) {
        double coins = 0;
        boolean unknown = rows.stream().anyMatch(List::isEmpty);
        for (var entry : totals(rows).entrySet()) {
            String key = entry.getKey();
            if (UpgradeCost.COINS.equals(key)) {
                coins += entry.getValue();
                continue;
            }
            OptionalDouble price = buying ? prices.bazaarBuy(key) : PartPrice.of(key, prices).coins();
            if (buying && price.isEmpty() && !key.startsWith("ESSENCE_")) {
                price = prices.lowestBin(key);
            }
            if (price.isPresent()) {
                coins += price.getAsDouble() * entry.getValue();
            } else {
                unknown = true;
            }
        }
        return new Quote(coins, unknown);
    }
}
