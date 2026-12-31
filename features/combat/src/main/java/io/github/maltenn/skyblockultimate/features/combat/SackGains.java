package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.RecipeStack;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What one sack message added and took out, by item name. A sack that compacts its items reports the raw item going in,
 * the raw item going out and the compacted one coming in: the raw item is the loot, so the other two are left out. The
 * same goes for what the player crafts out of the sacks, such as Revenant Viscera from flesh and string.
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
        // Rows of the same message join only afterwards: the loop runs over them.
        Map<String, Long> loot = new LinkedHashMap<>();
        for (var product : added.entrySet()) {
            String id = ids.apply(product.getKey()).orElse(null);
            if (id == null) continue;
            for (var recipe : recipes.producing(id)) {
                if (recipe.kind() != RecipeKind.CRAFTING || recipe.outputs().getFirst().count() != 1) continue;
                if (recipe.inputs().stream().map(RecipeStack::key).distinct().count() != 1) {
                    long made = crafted(product.getValue(), recipe.inputs(), added, removed, loot, ids);
                    product.setValue(product.getValue() - made);
                    continue;
                }
                String raw = rawNames.get(recipe.inputs().getFirst().key());
                long needed = recipe.inputs().stream().mapToLong(RecipeStack::count).sum();
                if (raw == null || needed <= 1) continue;
                long made = Math.min(product.getValue(), removed.get(raw) / needed);
                product.setValue(product.getValue() - made);
                removed.merge(raw, -made * needed, Long::sum);
            }
        }
        loot.forEach((name, count) -> added.merge(name, count, Long::sum));
        added.values().removeIf(count -> count == 0);
        removed.values().removeIf(count -> count == 0);
    }

    /**
     * How many of an item with several ingredients were crafted. A row is the sum of what went in and out, so flesh that
     * dropped meanwhile hides part of what the craft took: the ingredient that comes out as whole crafts says how many,
     * and what is missing from the others dropped and is loot.
     */
    private static long crafted(long product, List<RecipeStack> inputs, Map<String, Long> added,
            Map<String, Long> removed, Map<String, Long> loot, Function<String, Optional<String>> ids) {
        Map<String, Long> needed = new LinkedHashMap<>();
        inputs.forEach(input -> needed.merge(input.key(), input.count(), Long::sum));
        Map<String, String> names = new LinkedHashMap<>();
        for (var rows : List.of(added, removed)) {
            rows.keySet().forEach(name -> ids.apply(name).filter(needed::containsKey).ifPresent(id -> names.put(id, name)));
        }
        if (names.size() != needed.size()) return 0;
        long made = 0;
        for (var part : needed.entrySet()) {
            long taken = removed.getOrDefault(names.get(part.getKey()), 0L);
            if (taken % part.getValue() == 0) made = Math.max(made, taken / part.getValue());
        }
        if (made == 0) {
            made = Long.MAX_VALUE;
            for (var part : needed.entrySet()) {
                made = Math.min(made, removed.getOrDefault(names.get(part.getKey()), 0L) / part.getValue());
            }
        }
        if (made > product) return 0;
        for (var part : needed.entrySet()) {
            String name = names.get(part.getKey());
            long left = removed.getOrDefault(name, 0L) - made * part.getValue();
            // More taken out than the craft needed stays a removal.
            removed.computeIfPresent(name, (ignored, count) -> Math.max(0, left));
            if (left < 0) loot.merge(name, -left, Long::sum);
        }
        return made;
    }
}
