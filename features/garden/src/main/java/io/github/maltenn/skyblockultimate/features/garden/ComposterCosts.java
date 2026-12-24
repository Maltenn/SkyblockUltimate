package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.features.garden.ComposterUpgradeSheet.Upgrade;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.TreeMap;
import java.util.function.ToDoubleFunction;

/** What every tier costs, for the way to the last one. The menu itself only shows the next tier. */
record ComposterCosts(Map<Upgrade, Map<Integer, Step>> steps) {
    static final ComposterCosts DEFAULT = load();
    static final int LAST = 25;

    /** @param items SkyBlock ids and amounts */
    record Step(long brass, Map<String, Long> items) {}

    /** @param coins empty when an item has no price */
    record Rest(int tiers, long brass, Map<String, Long> items, OptionalDouble coins) {}

    private static ComposterCosts load() {
        var steps = new EnumMap<Upgrade, Map<Integer, Step>>(Upgrade.class);
        try (var in = ComposterCosts.class.getResourceAsStream("/data/garden/composter_costs.csv")) {
            for (String row : new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList()) {
                if (row.startsWith("#") || row.startsWith("upgrade,")) continue;
                var part = row.split(",", 4);
                var items = new LinkedHashMap<String, Long>();
                for (String item : part[3].split(" ")) {
                    int colon = item.indexOf(':');
                    items.put(item.substring(0, colon), Long.parseLong(item.substring(colon + 1)));
                }
                steps.computeIfAbsent(Upgrade.valueOf(part[0]), ignored -> new TreeMap<>())
                        .put(Integer.parseInt(part[1]), new Step(Long.parseLong(part[2]), items));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        for (var upgrade : Upgrade.values()) {
            var tiers = steps.get(upgrade);
            if (tiers == null || tiers.size() != LAST) throw new IllegalStateException("composter_costs.csv: " + upgrade);
        }
        return new ComposterCosts(steps);
    }

    /** Everything after this level. {@code price} gives coins per item, anything not finite when unknown. */
    Rest rest(Upgrade upgrade, int level, ToDoubleFunction<String> price) {
        return rest(Map.of(upgrade, level), price);
    }

    Rest rest(Map<Upgrade, Integer> levels, ToDoubleFunction<String> price) {
        int tiers = 0;
        long brass = 0;
        var items = new TreeMap<String, Long>();
        for (var entry : levels.entrySet()) {
            for (int tier = Math.max(0, entry.getValue()) + 1; tier <= LAST; tier++) {
                var step = steps.get(entry.getKey()).get(tier);
                tiers++;
                brass += step.brass();
                step.items().forEach((id, amount) -> items.merge(id, amount, Long::sum));
            }
        }
        double coins = 0;
        for (var item : items.entrySet()) coins += price.applyAsDouble(item.getKey()) * item.getValue();
        return new Rest(tiers, brass, items, Double.isFinite(coins) ? OptionalDouble.of(coins) : OptionalDouble.empty());
    }

    /** A menu cost that differs from the table means the table is out of date for this upgrade. */
    boolean agrees(Upgrade upgrade, ComposterUpgradeSheet.Entry entry) {
        return entry.cost().isEmpty() || entry.level() >= LAST
                || entry.cost().get().brass() == steps.get(upgrade).get(entry.level() + 1).brass();
    }

}
