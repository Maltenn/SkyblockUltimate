package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

/** The catalogue, and for an item it cannot make the recipe the player has opened in the game. */
record OpenedRecipes(Recipes catalogue, Function<String, List<Recipe>> opened) implements Recipes {
    @Override
    public List<Recipe> producing(String key) {
        var all = catalogue.producing(key);
        for (var recipe : all) {
            if ((recipe.kind() == RecipeKind.CRAFTING || recipe.kind() == RecipeKind.FORGE) && !recipe.inputs().isEmpty()) return all;
        }
        var own = opened.apply(key);
        if (own.isEmpty()) return all;
        if (all.isEmpty()) return own;
        var both = new java.util.ArrayList<>(all);
        both.addAll(own);
        return both;
    }

    @Override public List<Recipe> using(String key) { return catalogue.using(key); }
    @Override public Collection<Recipe> all() { return catalogue.all(); }
    @Override public List<Recipe> byKind(RecipeKind kind) { return catalogue.byKind(kind); }
    @Override public int size() { return catalogue.size(); }
    @Override public long version() { return catalogue.version(); }
    @Override public boolean available() { return catalogue.available(); }
    @Override public void viewerKinds(Set<RecipeKind> kinds) { catalogue.viewerKinds(kinds); }
    @Override public boolean visible(RecipeKind kind) { return catalogue.visible(kind); }
    @Override public long viewerVersion() { return catalogue.viewerVersion(); }
    @Override public Subscription load(Supplier<List<Recipe>> source) { return catalogue.load(source); }
}
