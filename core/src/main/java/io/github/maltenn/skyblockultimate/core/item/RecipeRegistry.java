package io.github.maltenn.skyblockultimate.core.item;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.RecipeStack;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public final class RecipeRegistry implements Recipes {
    private record Snapshot(long version, List<Recipe> all, Map<String, List<Recipe>> outputs,
                            Map<String, List<Recipe>> inputs, Map<RecipeKind, List<Recipe>> kinds) {
        static Snapshot empty(long version) {
            return new Snapshot(version, List.of(), Map.of(), Map.of(), Map.of());
        }
    }

    private final Executor io;
    private volatile Snapshot snapshot = Snapshot.empty(0);
    private volatile boolean available;
    private Object owner;

    public RecipeRegistry(Executor io) { this.io = io; }

    public void setAvailable(boolean present) { available = present; }
    public boolean available() { return available; }
    public long version() { return snapshot.version(); }
    public int size() { return snapshot.all().size(); }
    public Collection<Recipe> all() { return snapshot.all(); }
    public List<Recipe> byKind(RecipeKind kind) { return snapshot.kinds().getOrDefault(kind, List.of()); }
    public List<Recipe> producing(String key) { return snapshot.outputs().getOrDefault(key, List.of()); }
    public List<Recipe> using(String key) { return snapshot.inputs().getOrDefault(key, List.of()); }

    public synchronized Subscription load(Supplier<List<Recipe>> source) {
        if (owner != null) throw new IllegalStateException("Recipe catalogue already registered");
        Object token = new Object();
        owner = token;
        io.execute(() -> {
            var ids = new HashSet<String>();
            var rows = source.get().stream().filter(r -> ids.add(r.id())).toList();
            var outputs = index(rows, Recipe::outputs);
            var inputs = index(rows, Recipe::inputs);
            var kinds = Map.copyOf(rows.stream().collect(
                    Collectors.groupingBy(Recipe::kind, Collectors.toUnmodifiableList())));
            synchronized (this) {
                if (owner == token && !rows.isEmpty())
                    snapshot = new Snapshot(version() + 1, rows, outputs, inputs, kinds);
            }
        });
        return () -> release(token);
    }

    private synchronized void release(Object token) {
        if (owner != token) return;
        owner = null;
        if (size() > 0) snapshot = Snapshot.empty(version() + 1);
    }

    private static Map<String, List<Recipe>> index(List<Recipe> rows, Function<Recipe, List<RecipeStack>> side) {
        var result = new HashMap<String, List<Recipe>>();
        for (Recipe row : rows) {
            side.apply(row).stream().map(RecipeStack::key).distinct().forEach(key ->
                    result.computeIfAbsent(key, ignored -> new java.util.ArrayList<>()).add(row));
        }
        result.replaceAll((key, values) -> List.copyOf(values));
        return Map.copyOf(result);
    }
}
