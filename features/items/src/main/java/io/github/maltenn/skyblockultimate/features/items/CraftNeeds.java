package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.CraftUnlocks;
import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;

/**
 * What opens a recipe: a collection tier or a Slayer level from {@code data/items/craft_needs.tsv}
 * ({@code tools/recipes/build_craft_needs.py}), and the Heart of the Mountain tier the recipe itself names.
 */
final class CraftNeeds {
    private static final String HOTM = "Needs HotM ";

    private CraftNeeds() {}

    /** @param mountain the player's Heart of the Mountain tier, empty while nobody has seen it */
    static List<AccessoryNeed> of(Recipe recipe, PlayerProgress progress, OptionalLong mountain) {
        var needs = new ArrayList<>(of(recipe.outputs().getFirst().key(), progress));
        recipe.requirement().filter(text -> text.startsWith(HOTM)).ifPresent(text -> needs.add(AccessoryNeed.mountain(
                Integer.parseInt(text.substring(HOTM.length()).replaceFirst("\\D.*", "")), mountain)));
        return needs;
    }

    static List<AccessoryNeed> of(String output, PlayerProgress progress) {
        var needs = new ArrayList<AccessoryNeed>();
        CraftUnlocks.collection(output).ifPresent(need -> needs.add(AccessoryNeed.collection(need, progress)));
        CraftUnlocks.slayer(output).ifPresent(need -> needs.add(AccessoryNeed.use(need, progress, OptionalLong.empty())));
        return needs;
    }
}
