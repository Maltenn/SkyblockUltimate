package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.*;

/** Shared by command completion and the local menu on the client thread. */
final class RecipeBookSearch {
    private static RecipeBookSearch cached;
    private final Recipes recipes;
    private final Prices prices;
    private final long version, catalogue;
    private final Map<String, Entry> entries = new HashMap<>();
    private final List<Entry> sorted;
    private static final List<String> TIERS = List.of("Common", "Uncommon", "Rare", "Epic", "Legendary", "Mythic");

    static RecipeBookSearch index(Recipes recipes, Prices prices) {
        if (cached == null || cached.recipes != recipes || cached.prices != prices
                || cached.version != recipes.version() || cached.catalogue != prices.catalogVersion())
            cached = new RecipeBookSearch(recipes, prices);
        return cached;
    }

    private record Entry(String key, String name, String lower, String id,
                         Map<RecipeKind, List<Recipe>> makes, Map<RecipeKind, List<Recipe>> uses) {
        void add(Recipe recipe, boolean input) {
            var map = input ? uses : makes;
            map.computeIfAbsent(recipe.kind(), ignored -> new ArrayList<>()).add(recipe);
        }
    }

    RecipeBookSearch(Recipes recipes, Prices prices) {
        this.recipes = recipes;
        this.prices = prices;
        version = recipes.version();
        catalogue = prices.catalogVersion();
        for (var recipe : recipes.all()) {
            recipe.outputs().stream().map(RecipeStack::key).distinct().forEach(k -> entry(k).add(recipe, false));
            recipe.inputs().stream().map(RecipeStack::key).distinct().forEach(k -> entry(k).add(recipe, true));
        }
        sorted = entries.values().stream().sorted(Comparator.comparing(Entry::lower).thenComparing(Entry::key)).toList();
    }

    private Entry entry(String key) {
        return entries.computeIfAbsent(key, k -> {
            String name = label(prices, k);
            return new Entry(k, name, name.toLowerCase(Locale.ROOT), k.toLowerCase(Locale.ROOT),
                    new EnumMap<>(RecipeKind.class), new EnumMap<>(RecipeKind.class));
        });
    }

    private static String label(Prices prices, String key) {
        int split = key.indexOf(';');
        if (split > 0 && !RecipeBook.petKey(key))
            return ShoppingListBook.name(prices, key.substring(0, split)) + " " + key.substring(split + 1);
        if (split > 0 && split == key.length() - 2) {
            int tier = key.charAt(split + 1) - '0';
            if (tier >= 0 && tier < TIERS.size())
                return ShoppingListBook.name(prices, key.substring(0, split)) + " (" + TIERS.get(tier) + ")";
        }
        if (key.startsWith("ENCHANTMENT_")) {
            int end = key.lastIndexOf('_');
            if (end > 12) {
                try {
                    return ShoppingListBook.name(prices, key.substring(12, end)) + " "
                            + Format.roman(Integer.parseInt(key.substring(end + 1))) + " Book";
                } catch (NumberFormatException ignored) { /* Non-levelled item */ }
            }
        }
        return ShoppingListBook.name(prices, key);
    }

    String name(String key) { return entries.get(key).name; }

    List<Recipe> rows(String key, boolean uses, RecipeKind kind) {
        if (kind == null) return uses ? recipes.using(key) : recipes.producing(key);
        var e = entries.get(key);
        return (uses ? e.uses : e.makes).getOrDefault(kind, List.of());
    }

    record Matches(List<String> keys, String exact) {}

    private RecipeBookCommand lastRequest;
    private Matches lastMatches;

    Matches find(RecipeBookCommand request) {
        if (request.equals(lastRequest)) return lastMatches;
        String query = request.query().toLowerCase(Locale.ROOT);
        String[] words = query.split(" ");
        var first = new ArrayList<String>();
        var rest = new ArrayList<String>();
        String exact = null;
        int count = 0;
        outer: for (var e : sorted) {
            if (rows(e.key, request.uses(), request.kind()).isEmpty()) continue;
            for (String word : words)
                if (!e.id.contains(word) && !e.lower.contains(word)) continue outer;
            if (e.id.equals(query) || e.lower.equals(query)) {
                exact = e.key;
                count++;
            }
            (e.lower.startsWith(words[0]) || e.id.startsWith(words[0]) ? first : rest).add(e.key);
        }
        first.addAll(rest);
        lastRequest = request;
        lastMatches = new Matches(List.copyOf(first), count == 1 ? exact : null);
        return lastMatches;
    }

    List<String> suggest(String input) {
        var request = RecipeBookCommand.run(input);
        if (!request.error().isEmpty()) return List.of();
        String prefix = (request.kind() == null ? "" : "@" + RecipeBookModel.kind(request.kind()).toLowerCase(Locale.ROOT) + " ")
                + (request.uses() ? "uses:" : "");
        String query = request.query().toLowerCase(Locale.ROOT);
        return sorted.stream().filter(e -> (e.lower.contains(query) || e.id.contains(query))
                && !rows(e.key, request.uses(), request.kind()).isEmpty())
                .map(e -> prefix + e.name).distinct().limit(20).toList();
    }
}
