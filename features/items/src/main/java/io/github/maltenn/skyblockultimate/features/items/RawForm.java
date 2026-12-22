package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import java.util.HashSet;
import java.util.OptionalDouble;

/** An item as an amount of the one material it is compacted from: 1 enchanted cobblestone is 160 cobblestone. */
record RawForm(String id, double units) {
    static RawForm of(Recipes recipes, String item) {
        String id = item;
        double units = 1;
        var seen = new HashSet<String>();
        while (seen.add(id)) {
            RawForm below = below(recipes, id);
            if (below == null) break;
            id = below.id;
            units *= below.units;
        }
        return new RawForm(id, units);
    }

    private static RawForm below(Recipes recipes, String id) {
        for (Recipe recipe : recipes.producing(id)) {
            if (recipe.kind() != RecipeKind.CRAFTING || recipe.inputs().isEmpty()) continue;
            String only = recipe.inputs().getFirst().key();
            if (!recipe.inputs().stream().allMatch(input -> input.key().equals(only))) continue;
            long total = recipe.inputs().stream().mapToLong(input -> input.count()).sum();
            long made = recipe.outputs().getFirst().count();
            // Taking a block apart is not its raw form.
            if (total > made) return new RawForm(only, (double) total / made);
        }
        return null;
    }

    /** How many of the other item one of this is worth, if both come from the same material. */
    OptionalDouble per(RawForm other) {
        return id.equals(other.id) ? OptionalDouble.of(units / other.units) : OptionalDouble.empty();
    }
}
