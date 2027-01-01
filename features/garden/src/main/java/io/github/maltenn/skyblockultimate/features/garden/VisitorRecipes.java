package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import java.util.*;
import java.util.function.Supplier;

/** Both visitor planners walk producing() only. Owning a part never requires its recipe. */
record VisitorRecipes(Recipes catalogue, PlayerProgress progress) implements Recipes {
    String missing(String key) {
        var collection = CraftUnlocks.collection(key).orElse(null);
        if (collection != null) {
            var now = progress.collection(collection.collection(), collection.category());
            if (now.isPresent() && !collection.met(now.get())) return collection.text();
        }
        var slayer = CraftUnlocks.slayer(key).orElse(null);
        if (slayer != null && progress.slayer(slayer.what()).orElse(slayer.level()) < slayer.level())
            return slayer.what() + " Slayer " + slayer.level();
        return "";
    }

    /** Only explain a missing part on the winning route, never a rejected alternative. */
    String blocker(RecipePlan plan) {
        for (String id : plan.rawMissing().keySet()) {
            String need = missing(id);
            if (!need.isEmpty()) return need;
        }
        return "";
    }

    @Override
    public List<Recipe> producing(String key) {
        var all = catalogue.producing(key);
        if (all.isEmpty() || missing(key).isEmpty()) return all;
        return all.stream().filter(recipe -> recipe.kind() != RecipeKind.CRAFTING).toList();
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
