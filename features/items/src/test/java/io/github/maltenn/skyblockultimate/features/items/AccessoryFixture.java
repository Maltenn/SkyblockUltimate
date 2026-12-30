package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import java.util.*;
import java.util.function.Supplier;

/** The advice for a bag, with the steps the mod ships or with recipes of the test's own. */
final class AccessoryFixture {
    private AccessoryFixture() {}

    static AccessoryAdvice advice(AccessoryBook book, Prices prices, ItemUpgrades items, boolean recombs, long tax, double claim) {
        var routes = new AccessoryRoutes(prices, recipes(), items, PlayerProgress.NONE, OptionalLong.empty(), tax, claim);
        return new AccessoryAdvice(book, new AccessorySteps(book, routes, prices, items, recombs), prices, items, tax, claim);
    }

    static Recipes recipes(Recipe... recipes) {
        var all = List.of(recipes);
        return new Recipes() {
            @Override public List<Recipe> producing(String key) {
                return all.stream().filter(r -> r.outputs().stream().anyMatch(o -> o.key().equals(key))).toList();
            }
            @Override public List<Recipe> using(String key) { return List.of(); }
            @Override public Collection<Recipe> all() { return all; }
            @Override public List<Recipe> byKind(RecipeKind kind) { return List.of(); }
            @Override public int size() { return all.size(); }
            @Override public long version() { return 0; }
            @Override public boolean available() { return true; }
            @Override public void viewerKinds(Set<RecipeKind> kinds) {}
            @Override public boolean visible(RecipeKind kind) { return true; }
            @Override public long viewerVersion() { return 0; }
            @Override public Subscription load(Supplier<List<Recipe>> source) { throw new UnsupportedOperationException(); }
        };
    }
}
