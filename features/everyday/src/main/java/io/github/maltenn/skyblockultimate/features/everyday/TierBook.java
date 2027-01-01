package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.CollectionProgress;
import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The known collections of one profile, and which item counts for which of them. */
public final class TierBook {
    public String category(String id) { return categories.getOrDefault(id, ""); }

    void put(CollectionProgress read, String category) {
        put(read);
        if (!category.isBlank() && entries.containsKey(read.id())) categories.put(read.id(), category);
    }

    /** A stack of an item is worth {@code count} of a collection: 160 for an enchanted form. */
    record Share(String id, long count) {}

    private static final int MAX = 300;
    /** Mushrooms are one collection of two items. */
    private static final Map<String, String> SAME = Map.of("RED_MUSHROOM", "MUSHROOM_COLLECTION",
            "BROWN_MUSHROOM", "MUSHROOM_COLLECTION");

    private final Map<String, CollectionProgress> entries = new LinkedHashMap<>();
    private final Collection<CollectionProgress> readings = java.util.Collections.unmodifiableCollection(entries.values());
    private final Map<String, String> categories = new HashMap<>();
    private final Map<String, Optional<Share>> shares = new HashMap<>();
    private long recipeVersion = -1;

    void put(CollectionProgress read) {
        CollectionProgress old = entries.get(read.id());
        // A co-op's rounded sum says nothing new while our number fits it.
        // Except when it reached the last tier meanwhile: then it is no longer open.
        boolean finished = old != null && old.unfinished() && !read.unfinished()
                && read.have() + read.error() >= old.goals().getLast();
        if (old != null && !finished && read.error() > 0 && Math.abs(old.have() - read.have()) <= read.error()) return;
        if (old == null && entries.size() >= MAX) return;
        // The category page names only the next tier. Keep the later ones from the collection's own page.
        if (old != null && read.goals().size() == 1 && old.goals().contains(read.goal())) {
            read = new CollectionProgress(read.id(), read.name(), read.tier(), read.have(), read.error(),
                    old.goals().subList(old.goals().indexOf(read.goal()), old.goals().size()), read.reward(), read.readAt(), false);
        }
        if (old == null) shares.clear();
        entries.put(read.id(), read);
    }

    CollectionProgress get(String id) {
        return entries.get(id);
    }

    public Collection<CollectionProgress> all() {
        return readings;
    }

    CollectionProgress add(String id, double delta) {
        var next = entries.get(id);
        next = next.with(Math.max(0, next.have() + delta));
        entries.put(id, next);
        return next;
    }

    /** Unfinished collections, the closest to their next tier first. */
    public List<CollectionProgress> closest() {
        return entries.values().stream().filter(CollectionProgress::unfinished)
                .sorted(Comparator.comparingDouble(CollectionProgress::share).reversed().thenComparing(CollectionProgress::name)).toList();
    }

    Optional<CollectionProgress> named(String name) {
        var found = entries.values().stream().filter(e -> e.name().equalsIgnoreCase(name)).findFirst();
        if (found.isPresent() || name.isBlank()) return found;
        var near = entries.values().stream()
                .filter(e -> e.name().regionMatches(true, 0, name, 0, name.length())).toList();
        return near.size() == 1 ? Optional.of(near.getFirst()) : Optional.empty();
    }

    Optional<Share> share(String key, Recipes recipes) {
        if (recipes.version() != recipeVersion) {
            recipeVersion = recipes.version();
            shares.clear();
        }
        var known = shares.get(key);
        if (known == null) {
            known = find(key, recipes, 3);
            shares.put(key, known);
        }
        return known;
    }

    private Optional<Share> find(String key, Recipes recipes, int depth) {
        String id = SAME.getOrDefault(key, key);
        if (entries.containsKey(id)) return Optional.of(new Share(id, 1));
        if (depth == 0) return Optional.empty();
        for (Recipe recipe : recipes.producing(key)) {
            if (recipe.kind() != RecipeKind.CRAFTING || recipe.outputs().size() != 1 || recipe.inputs().isEmpty()) continue;
            String input = recipe.inputs().getFirst().key();
            long in = 0;
            for (var part : recipe.inputs()) in = part.key().equals(input) && in >= 0 ? in + part.count() : -1;
            long out = recipe.outputs().getFirst().count();
            if (in <= 0 || out <= 0 || in % out != 0) continue;
            var base = find(input, recipes, depth - 1);
            if (base.isPresent()) return Optional.of(new Share(base.get().id(), base.get().count() * (in / out)));
        }
        return Optional.empty();
    }

    String encode() {
        var out = new StringBuilder();
        for (CollectionProgress e : entries.values()) {
            out.append(e.id()).append('\t').append(e.name()).append('\t').append(e.tier()).append('\t')
                    .append(Math.round(e.have())).append('\t').append(Math.round(e.error())).append('\t');
            for (int i = 0; i < e.goals().size(); i++) out.append(i == 0 ? "" : ",").append(e.goals().get(i));
            out.append('\t').append(e.reward()).append('\t').append(e.readAt()).append('\t').append(e.counted()).append('\n');
            // Older readers skip metadata lines and still load every nine-field reading.
            String category = category(e.id());
            if (!category.isEmpty()) out.append("category\t").append(e.id()).append('\t').append(category).append('\n');
        }
        return out.toString();
    }

    public static TierBook decode(String saved) {
        var book = new TierBook();
        for (String line : saved.split("\n")) {
            String[] part = line.split("\t", -1);
            if (part.length == 3 && part[0].equals("category") && book.entries.containsKey(part[1]))
                book.categories.put(part[1], part[2]);
            if (part.length != 9 || book.entries.size() >= MAX) continue;
            try {
                var goals = new ArrayList<Long>();
                if (!part[5].isEmpty()) for (String goal : part[5].split(",")) goals.add(Long.parseLong(goal));
                goals.sort(null);
                book.entries.put(part[0], new CollectionProgress(part[0], part[1], Integer.parseInt(part[2]), Double.parseDouble(part[3]),
                        Double.parseDouble(part[4]), goals, part[6], Long.parseLong(part[7]), Boolean.parseBoolean(part[8])));
            } catch (IllegalArgumentException damaged) {
                // The next look at the menu brings it back.
            }
        }
        return book;
    }
}
