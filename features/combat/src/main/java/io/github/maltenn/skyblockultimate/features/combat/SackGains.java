package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.RecipeStack;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What one sack message added and took out, by item name. A sack that compacts its items reports the raw item going in,
 * the raw item going out and the compacted one coming in: the raw item is the loot, so the other two are left out.
 */
record SackGains(Map<String, Long> added, Map<String, Long> removed) {
    static SackGains read(Iterable<String> hover, Pattern row, Function<String, Optional<String>> ids, Recipes recipes) {
        Map<String, Long> added = new LinkedHashMap<>();
        Map<String, Long> removed = new LinkedHashMap<>();
        for (String part : hover) {
            for (String line : part.split("\\n")) {
                Matcher match = row.matcher(line);
                if (!match.matches()) continue;
                long delta = Long.parseLong(match.group("delta").replace(",", ""));
                if (delta != 0) (delta > 0 ? added : removed).merge(match.group("item").strip(), Math.abs(delta), Long::sum);
            }
        }
        if (!added.isEmpty() && !removed.isEmpty()) uncompact(added, removed, ids, recipes);
        return new SackGains(added, removed);
    }

    private static void uncompact(Map<String, Long> added, Map<String, Long> removed,
            Function<String, Optional<String>> ids, Recipes recipes) {
        Map<String, String> rawNames = new LinkedHashMap<>();
        removed.keySet().forEach(name -> ids.apply(name).ifPresent(id -> rawNames.put(id, name)));
        for (var product : added.entrySet()) {
            String id = ids.apply(product.getKey()).orElse(null);
            if (id == null) continue;
            for (var recipe : recipes.producing(id)) {
                if (recipe.kind() != RecipeKind.CRAFTING || recipe.outputs().getFirst().count() != 1
                        || recipe.inputs().stream().map(RecipeStack::key).distinct().count() != 1) continue;
                String raw = rawNames.get(recipe.inputs().getFirst().key());
                long needed = recipe.inputs().stream().mapToLong(RecipeStack::count).sum();
                if (raw == null || needed <= 1) continue;
                long made = Math.min(product.getValue(), removed.get(raw) / needed);
                product.setValue(product.getValue() - made);
                removed.merge(raw, -made * needed, Long::sum);
            }
        }
        added.values().removeIf(count -> count == 0);
        removed.values().removeIf(count -> count == 0);
    }
}
