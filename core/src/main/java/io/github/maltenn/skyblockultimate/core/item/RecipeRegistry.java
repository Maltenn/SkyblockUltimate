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
    private volatile java.util.Set<RecipeKind> visible = java.util.Set.of();
    private volatile long changes;

    public void viewerKinds(java.util.Set<RecipeKind> kinds) {
        visible = java.util.Set.copyOf(kinds);
        changes++;
    }

    public boolean visible(RecipeKind kind) { return available && visible.contains(kind); }
    public long viewerVersion() { return changes + version(); }

    public RecipeRegistry(Executor io) { this.io = io; }

    public void setAvailable(boolean present) { available = present; }
    public boolean available() { return available; }
    public long version() { return snapshot.version(); }
    public int size() { return snapshot.all().size(); }
    public Collection<Recipe> all() { return snapshot.all(); }
    public List<Recipe> byKind(RecipeKind kind) { return snapshot.kinds().getOrDefault(kind, List.of()); }
    public List<Recipe> producing(String key) { return snapshot.outputs().getOrDefault(key, List.of()); }
    public List<Recipe> using(String key) { return snapshot.inputs().getOrDefault(key, List.of()); }

    // The bundled data is immutable across sessions. Initialize lazily on the IO worker.
    private static final class Bundle {
        static final Snapshot INDEX = build(RecipeData.bundled().recipes());
    }

    public void loadBundled() { install(() -> Bundle.INDEX); }

    public Subscription load(Supplier<List<Recipe>> source) {
        return install(() -> build(source.get()));
    }

    private static Snapshot build(List<Recipe> recipes) {
        var ids = new HashSet<String>();
        var rows = recipes.stream().filter(r -> ids.add(r.id())).toList();
        var kinds = Map.copyOf(rows.stream().collect(
                Collectors.groupingBy(Recipe::kind, Collectors.toUnmodifiableList())));
        return new Snapshot(0, rows, index(rows, Recipe::outputs), index(rows, Recipe::inputs), kinds);
    }

    private synchronized Subscription install(Supplier<Snapshot> source) {
        if (owner != null) throw new IllegalStateException("Recipe catalogue already registered");
        Object token = new Object();
        owner = token;
        io.execute(() -> {
            var next = source.get();
            synchronized (this) {
                if (owner == token && !next.all.isEmpty())
                    snapshot = new Snapshot(version() + 1, next.all, next.outputs, next.inputs, next.kinds);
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
