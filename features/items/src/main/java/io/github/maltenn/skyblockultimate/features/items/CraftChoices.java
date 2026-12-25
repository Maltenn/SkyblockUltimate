package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import java.util.*;

/** Profile-local session favourites. Only the active guide expires on a short trip. */
final class CraftChoices {
    static final Kept<CraftChoices> SESSION = new Kept<>(CraftChoices::new);
    static final Setting<Boolean> ENABLED = Setting.toggle("items.crafting_helper.enabled", true);
    private static final long TRIP = 300_000;
    private final Deque<Recipe> recent = new ArrayDeque<>();
    private final List<Recipe> pins = new ArrayList<>();
    private Recipe selected;
    private long last;

    void select(Recipe recipe, long now) {
        selected = recipe;
        last = now;
        if (recipe == null) return;
        recent.remove(recipe);
        recent.addFirst(recipe);
        if (recent.size() > 8) recent.removeLast();
    }

    Recipe current(Recipes recipes, long now) {
        if (selected == null) return null;
        if (now < last || now - last > TRIP || !recipes.producing(key(selected)).contains(selected))
            selected = null;
        last = now;
        return selected;
    }

    /** The guide without counting as a use, so asking does not keep it alive. */
    Recipe peek(long now) { return now < last || now - last > TRIP ? null : selected; }

    boolean pinned(Recipe recipe) { return pins.contains(recipe); }

    void toggle(Recipe recipe) {
        if (!pins.remove(recipe)) pins.add(recipe);
    }

    static String key(Recipe recipe) { return recipe.outputs().getFirst().key(); }

    Map<Recipe, String> saved(RecipeBookDetails details) {
        var result = new LinkedHashMap<Recipe, String>();
        for (var row : pins) result.put(row, "Pinned");
        var settings = details.settings();
        if (details.values().get(SkyblockValues.PROFILE_ID).isPresent()
                && settings.get(Setting.toggle("items.shopping_list.enabled", true))) {
            var book = ShoppingListBook.resolve(settings.get(ShoppingList.ITEMS),
                    settings.get(ShoppingList.FOLLOW) ? settings.get(SupercraftPresets.TARGETS) : "",
                    details.prices(), details.recipes());
            for (var goal : book.goals())
                for (var row : details.recipes().producing(goal.key()))
                    if (row.kind() == RecipeKind.CRAFTING) result.putIfAbsent(row, "Buy list");
        }
        for (var row : recent) result.putIfAbsent(row, "Recent");
        result.keySet().removeIf(row -> !details.recipes().producing(key(row)).contains(row));
        return result;
    }
}
