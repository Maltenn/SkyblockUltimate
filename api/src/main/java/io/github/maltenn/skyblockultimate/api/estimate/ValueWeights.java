package io.github.maltenn.skyblockultimate.api.estimate;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** How much of each upgrade's price counts toward a resale value, and what an item has for free. */
@Experimental
public record ValueWeights(Map<String, Double> shares, Map<String, Integer> free, int skipped) {
    private static final class Holder {
        static final ValueWeights TABLE = parse(UpgradeTable.resource("value_weights.tsv"));
    }

    public static ValueWeights load() {
        return Holder.TABLE;
    }

    public static ValueWeights parse(List<String> lines) {
        Map<String, Double> shares = new HashMap<>();
        Map<String, Integer> free = new HashMap<>();
        int skipped = 0;
        for (String line : lines) {
            if (line.isBlank() || line.startsWith("#")) continue;
            String[] c = line.split("\t", -1);
            try {
                if (c.length == 3 && c[0].equals("weight") && !c[1].isBlank()) {
                    double share = Double.parseDouble(c[2]);
                    if (share >= 0 && share <= 1) {
                        shares.put(c[1], share);
                        continue;
                    }
                } else if (c.length == 4 && c[0].equals("free") && !c[1].isBlank() && !c[2].isBlank()) {
                    free.put(key(c[1], c[2]), Integer.parseInt(c[3]));
                    continue;
                }
            } catch (NumberFormatException invalid) {
                // counted below
            }
            skipped++;
        }
        return new ValueWeights(Map.copyOf(shares), Map.copyOf(free), skipped);
    }

    /** An unknown category counts like any other upgrade. */
    public double share(String category) {
        return shares.getOrDefault(category, shares.getOrDefault("other", 0.6));
    }

    /** The level of this enchantment the item is made with, or 0. */
    public int freeLevel(String itemId, String enchant) {
        return Math.max(free.getOrDefault(key("*", enchant), 0), free.getOrDefault(key(itemId, enchant), 0));
    }

    private static String key(String item, String enchant) {
        return item.toUpperCase(Locale.ROOT) + " " + enchant.toUpperCase(Locale.ROOT);
    }
}
