package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.RecipeStack;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

/** How long farming something yourself takes, down to the plain crops it is crafted from. */
final class FarmTime {
    private FarmTime() {}

    private static final Map<String, String> CROPS = crops();

    private static Map<String, String> crops() {
        Map<String, String> result = new HashMap<>();
        for (var crop : FarmingRate.TOOLS.values()) result.put(crop.itemId(), crop.name());
        result.put("MOONFLOWER", "Moonflower");
        result.put("BROWN_MUSHROOM", "Mushroom");
        return Map.copyOf(result);
    }

    static boolean isCrop(String id) {
        return CROPS.containsKey(id);
    }

    static String itemId(String crop) {
        if (crop.equals("Moonflower")) return "MOONFLOWER";
        for (var known : FarmingRate.TOOLS.values()) if (known.name().equals(crop)) return known.itemId();
        throw new IllegalArgumentException(crop);
    }

    /** One item in plain crops, empty when anything else goes into it. Compacting chains are at most three deep. */
    static Optional<Map<String, Double>> raw(Recipes recipes, String id, int depth) {
        String crop = CROPS.get(id);
        if (crop != null) return Optional.of(Map.of(crop, 1.0));
        if (depth == 0) return Optional.empty();
        for (Recipe recipe : recipes.producing(id)) {
            if (recipe.kind() != RecipeKind.CRAFTING || recipe.inputs().isEmpty()) continue;
            var made = raw(recipes, id, recipe, depth);
            if (made.isPresent()) return made;
        }
        return Optional.empty();
    }

    private static Optional<Map<String, Double>> raw(Recipes recipes, String id, Recipe recipe, int depth) {
        long output = 0;
        for (RecipeStack stack : recipe.outputs()) if (stack.key().equals(id)) output += stack.count();
        if (output <= 0) return Optional.empty();
        Map<String, Double> total = new HashMap<>();
        for (RecipeStack stack : recipe.inputs()) {
            var part = raw(recipes, stack.key(), depth - 1);
            if (part.isEmpty()) return Optional.empty();
            double count = (double) stack.count() / output;
            part.get().forEach((crop, each) -> total.merge(crop, each * count, Double::sum));
        }
        return Optional.of(total);
    }

    /** Seconds at the player's own pace, empty unless every item comes from crops whose pace is known. */
    static OptionalLong seconds(List<Map.Entry<String, Long>> items, Recipes recipes, Map<String, Long> rates) {
        double hours = 0;
        for (var item : items) {
            var crops = raw(recipes, item.getKey(), 4).orElse(null);
            if (crops == null) return OptionalLong.empty();
            for (var crop : crops.entrySet()) {
                long rate = rates.getOrDefault(crop.getKey(), 0L);
                if (rate <= 0) return OptionalLong.empty();
                hours += crop.getValue() * item.getValue() / rate;
            }
        }
        return hours > 0 ? OptionalLong.of((long) Math.ceil(hours * 3600)) : OptionalLong.empty();
    }
}
