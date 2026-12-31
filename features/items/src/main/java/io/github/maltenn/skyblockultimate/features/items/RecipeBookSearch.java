package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.*;
import java.util.stream.Stream;

/** Shared by command completion and the local menu on the client thread. */
final class RecipeBookSearch {
    private static RecipeBookSearch cached;
    private final Recipes recipes;
    private final Prices prices;
    private final long version, catalogue;
    private final Map<String, Entry> entries = new HashMap<>();
    private final List<Entry> sorted;
    private final List<Entry> mobs = new ArrayList<>();
    final ItemSources sources;
    private static final String MOB = "mob:";
    private static final List<String> TIERS = List.of("Common", "Uncommon", "Rare", "Epic", "Legendary", "Mythic",
            "Divine", "Special", "Very Special");

    static RecipeBookSearch index(Recipes recipes, Prices prices) {
        // The index outlives a warp, and must not hold the feature behind the opened recipes.
        if (recipes instanceof OpenedRecipes with) recipes = with.catalogue();
        if (cached == null || cached.recipes != recipes || cached.prices != prices
                || cached.version != recipes.version() || cached.catalogue != prices.catalogVersion())
            cached = new RecipeBookSearch(recipes, prices, ItemSources.bundled());
        return cached;
    }

    private record Entry(String key, String name, String lower, String id,
                         Map<RecipeKind, List<Recipe>> makes, Map<RecipeKind, List<Recipe>> uses) {
        void add(Recipe recipe, boolean input) {
            var map = input ? uses : makes;
            map.computeIfAbsent(recipe.kind(), ignored -> new ArrayList<>()).add(recipe);
        }
    }

    RecipeBookSearch(Recipes recipes, Prices prices) { this(recipes, prices, ItemSources.EMPTY); }

    RecipeBookSearch(Recipes recipes, Prices prices, ItemSources sources) {
        this.sources = sources;
        this.recipes = recipes;
        this.prices = prices;
        version = recipes.version();
        catalogue = prices.catalogVersion();
        for (var recipe : recipes.all()) {
            recipe.outputs().stream().map(RecipeStack::key).distinct().forEach(k -> entry(k).add(recipe, false));
            recipe.inputs().stream().map(RecipeStack::key).distinct().forEach(k -> entry(k).add(recipe, true));
        }
        sources.dropped().forEach(this::entry);
        sources.allTrades().forEach(list -> list.forEach(t -> {
            entry(t.result().key());
            entry(t.cost().key());
        }));
        var names = new HashMap<String, Integer>();
        sources.mobs.forEach(mob -> names.merge(mob.name(), 1, Integer::sum));
        for (int i = 0; i < sources.mobs.size(); i++) {
            var mob = sources.mobs.get(i);
            if (mob.drops().isEmpty()) continue;
            String name = mob.name() + (names.get(mob.name()) > 1 && mob.level() > 0 ? " [Lv" + mob.level() + "]" : "");
            mobs.add(new Entry(MOB + i, name, name.toLowerCase(Locale.ROOT), "", Map.of(), Map.of()));
        }
        mobs.sort(Comparator.comparing(Entry::lower));
        sorted = entries.values().stream().sorted(Comparator.comparing(Entry::lower).thenComparing(Entry::key)).toList();
    }

    private Entry entry(String key) {
        return entries.computeIfAbsent(key, k -> {
            String name = label(prices, k);
            return new Entry(k, name, name.toLowerCase(Locale.ROOT), k.toLowerCase(Locale.ROOT),
                    new EnumMap<>(RecipeKind.class), new EnumMap<>(RecipeKind.class));
        });
    }

    /** The words the game shows for a price key: books, shards, pets and potions are not in its item list. */
    static String label(Prices prices, String key) {
        int split = key.indexOf(';');
        if (key.startsWith("POTION_") && split > 7 && key.substring(split + 1).matches("[1-9]\\d?"))
            return ShoppingListBook.name(prices, key.substring(7, split)) + " "
                    + Format.roman(Integer.parseInt(key.substring(split + 1))) + " Potion";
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
                    return ProductNames.enchantmentName(key.substring(12, end)) + " "
                            + Format.roman(Integer.parseInt(key.substring(end + 1))) + " Book";
                } catch (NumberFormatException ignored) { /* Non-levelled item */ }
            }
        }
        return ShoppingListBook.name(prices, key);
    }

    String name(String key) {
        return mob(key).isPresent() ? sources.mobs.get(mob(key).getAsInt()).name() : entries.get(key).name;
    }

    /** The mob a result stands for, by its place in {@link ItemSources#mobs}. */
    static OptionalInt mob(String key) {
        return key.startsWith(MOB) ? OptionalInt.of(Integer.parseInt(key.substring(MOB.length()))) : OptionalInt.empty();
    }

    static String mob(int index) { return MOB + index; }

    /** Whether the item has a page for this request: a recipe, or a mob or trade it comes from. */
    boolean shown(String key, RecipeBookCommand request) {
        return !request.drops() && !rows(key, request.uses(), request.kind()).isEmpty()
                || !request.uses() && request.kind() == null && sources.count(key) > 0;
    }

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
            if (!shown(e.key, request)) continue;
            for (String word : words)
                if (!e.id.contains(word) && !e.lower.contains(word)) continue outer;
            if (e.id.equals(query) || e.lower.equals(query)) {
                exact = e.key;
                count++;
            }
            (e.lower.startsWith(words[0]) || e.id.startsWith(words[0]) ? first : rest).add(e.key);
        }
        first.addAll(rest);
        // Every mob would bury the items, so they need a name or @drop.
        if (!request.uses() && request.kind() == null && (request.drops() || !query.isBlank())) {
            next: for (var mob : mobs) {
                for (String word : words) if (!mob.lower.contains(word)) continue next;
                if (mob.lower.equals(query)) {
                    exact = mob.key;
                    count++;
                }
                first.add(mob.key);
            }
        }
        lastRequest = request;
        lastMatches = new Matches(List.copyOf(first), count == 1 ? exact : null);
        return lastMatches;
    }

    List<String> suggest(String input) {
        var request = RecipeBookCommand.run(input);
        if (!request.error().isEmpty()) return List.of();
        String prefix = request.now() ? "@now " : request.profit()
                ? "@profit " + (request.kind() == RecipeKind.FORGE ? "@forge " : "") : request.drops() ? "@drop " : (request.kind() == null ? "" : "@" + RecipeBookModel.kind(request.kind()).toLowerCase(Locale.ROOT) + " ")
                + (request.uses() ? "uses:" : "");
        String query = request.query().toLowerCase(Locale.ROOT);
        var living = request.uses() || request.kind() != null || query.isBlank() && !request.drops()
                ? Stream.<Entry>empty() : mobs.stream().filter(e -> e.lower.contains(query));
        return Stream.concat(sorted.stream().filter(e -> (e.lower.contains(query) || e.id.contains(query))
                && shown(e.key, request)), living)
                .map(e -> prefix + e.name).distinct().limit(20).toList();
    }
}
