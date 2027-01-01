package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.UpgradeTable;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Applied to level-scaled stats before any pet perks. Tier Boost selects the row in DamagePets instead. */
record DamagePetItem(String id, String name, String effect, double amount) {
    static final String BOOST = "PET_ITEM_TIER_BOOST";
    static final Map<String, DamagePetItem> ITEMS = load();

    private static Map<String, DamagePetItem> load() {
        var items = new LinkedHashMap<String, DamagePetItem>();
        for (String line : UpgradeTable.resource("damage_pet_items.tsv")) {
            String[] c = line.split("\t");
            items.put(c[0], new DamagePetItem(c[0], c[1], c[2], Double.parseDouble(c[3])));
        }
        return Collections.unmodifiableMap(items);
    }

    static String name(String id, Prices prices) {
        var item = ITEMS.get(id);
        if (item != null) return item.name();
        return prices.nameForId(id).orElseGet(() -> CompactorReading.words(id.startsWith("PET_ITEM_") ? id.substring(9) : id));
    }

    void apply(Map<String, Double> stats) {
        double factor = 1 + amount / 100;
        switch (effect) {
            case "tier", "true_defense" -> { }
            case "all" -> stats.replaceAll((key, value) -> value * factor);
            case "crit" -> {
                stats.computeIfPresent("crit_chance", (key, value) -> value * factor);
                stats.computeIfPresent("crit_damage", (key, value) -> value * factor);
            }
            case "strength_percent", "intelligence_percent" ->
                    stats.computeIfPresent(effect.substring(0, effect.indexOf('_')), (key, value) -> value * factor);
            default -> stats.merge(effect, amount, Double::sum);
        }
    }
}
