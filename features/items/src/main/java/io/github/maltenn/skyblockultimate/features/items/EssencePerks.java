package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.UpgradeTable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * What every tier of an essence shop perk costs, which the shop itself never shows ahead.
 * From NotEnoughUpdates-REPO (tools/recipes/build_essence_perks.py).
 */
record EssencePerks(Map<String, Map<String, List<Long>>> shops, int skipped) {
    private static final class Holder {
        static final EssencePerks TABLE = parse(UpgradeTable.resource("essence_perks.tsv"));
    }

    static EssencePerks load() {
        return Holder.TABLE;
    }

    /** Lower-case perk names of one shop, empty for a shop the table does not know. */
    Set<String> perks(String type) {
        return shops.getOrDefault(type, Map.of()).keySet();
    }

    /** The cost of each tier from the first, or an empty list for a perk the table does not know. */
    List<Long> tiers(String type, String perk) {
        return shops.getOrDefault(type, Map.of()).getOrDefault(perk.toLowerCase(Locale.ROOT), List.of());
    }

    static EssencePerks parse(List<String> lines) {
        Map<String, Map<String, List<Long>>> shops = new HashMap<>();
        int skipped = 0;
        for (String line : lines) {
            String[] c = line.split("\t", -1);
            try {
                if (c.length != 3 || c[0].isBlank() || c[1].isBlank()) {
                    skipped++;
                    continue;
                }
                List<Long> costs = new ArrayList<>();
                for (String cost : c[2].split(",", -1)) costs.add(Long.parseLong(cost));
                if (costs.stream().anyMatch(cost -> cost <= 0)) {
                    skipped++;
                    continue;
                }
                shops.computeIfAbsent(c[0], key -> new HashMap<>())
                        .put(c[1].toLowerCase(Locale.ROOT), List.copyOf(costs));
            } catch (NumberFormatException invalid) {
                skipped++;
            }
        }
        shops.replaceAll((type, perks) -> Map.copyOf(perks));
        return new EssencePerks(Map.copyOf(shops), skipped);
    }
}
