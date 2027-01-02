package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.RecipeStack;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.skyblock.CollectionProgress;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.features.items.CraftPlanUnlocks.Unlock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.Function;

final class CraftPlanBook {
    private static final int RECIPES = 150;
    private static final int UNLOCKS = 400;

    record Item(String name, Optional<String> id) {
        String key() {
            return id.orElse(name).toLowerCase(Locale.ROOT);
        }
    }
    record Material(Item item, long perCraft, boolean derived) {}
    /**
     * @param forge made at the Forge, never by Supercraft
     * @param coins what one craft costs besides its materials, 50M for Divan's Drill
     */
    record Recipe(Item item, int output, List<Material> materials, boolean locked, boolean forge, long coins) {
        Recipe(Item item, int output, List<Material> materials, boolean locked) {
            this(item, output, materials, locked, false, 0);
        }
    }
    /** @param waiting locked while a level or tier it needs was not there yet: reaching that opens it */
    record Saved(Recipe recipe, long seen, Map<Item, Long> owned, boolean waiting) {
        Saved(Recipe recipe, long seen, Map<Item, Long> owned) {
            this(recipe, seen, owned, false);
        }
    }

    private final Map<String, Saved> recipes = new LinkedHashMap<>();
    private final Map<String, Unlock> unlocks = new LinkedHashMap<>();
    private final Set<String> readCollections = new HashSet<>();
    /** By item id, for recipes this profile has not opened yet. */
    private Function<String, Optional<Recipe>> catalogue = id -> Optional.empty();

    /** Share the profile's observations without retaining the planner or its catalogue callback. */
    CraftPlanBook observations() {
        var copy = new CraftPlanBook();
        copy.recipes.putAll(recipes);
        copy.unlocks.putAll(unlocks);
        return copy;
    }

    void catalogue(Function<String, Optional<Recipe>> source) {
        catalogue = source;
    }

    /** The shared catalogue's recipe, crafted before forged. It cannot tell what this profile has unlocked. */
    static Optional<Recipe> known(Recipes recipes, Function<String, String> name, String id) {
        var all = recipes.producing(id).stream().filter(r -> !r.inputs().isEmpty()).toList();
        for (var kind : List.of(RecipeKind.CRAFTING, RecipeKind.FORGE)) {
            for (var recipe : all) {
                if (recipe.kind() != kind) continue;
                long output = recipe.outputs().stream().filter(o -> o.key().equals(id)).mapToLong(RecipeStack::count).sum();
                var parts = new LinkedHashMap<String, Long>();
                for (var part : recipe.inputs()) parts.merge(part.key(), part.count(), CraftPlanner::add);
                if (output <= 0 || output > Integer.MAX_VALUE || unpacks(recipes, id, output, parts)) continue;
                return Optional.of(new Recipe(new Item(name.apply(id), Optional.of(id)), (int) output, parts.entrySet().stream()
                        .map(p -> new Material(new Item(name.apply(p.getKey()), Optional.of(p.getKey())), p.getValue(), false))
                        .toList(), false, kind == RecipeKind.FORGE, recipe.coins()));
            }
        }
        return Optional.empty();
    }

    /** Nine diamonds out of a block of them: that way round nobody plans, and the block would be what is missing. */
    private static boolean unpacks(Recipes recipes, String id, long output, Map<String, Long> parts) {
        return output > 1 && parts.size() == 1 && recipes.producing(parts.keySet().iterator().next()).stream()
                .anyMatch(r -> r.kind() == RecipeKind.CRAFTING && !r.inputs().isEmpty()
                        && r.inputs().stream().allMatch(input -> input.key().equals(id)));
    }

    static Saved capture(Menu menu, SupercraftReading.Reading reading, long now) {
        var materials = new ArrayList<Material>();
        var owned = new LinkedHashMap<Item, Long>();
        for (var input : reading.ingredients()) {
            var item = new Item(input.name(), input.id());
            // SupercraftReading merges grid and lore. Only the grid can establish a stack count.
            boolean grid = menu.items().stream().anyMatch(stack -> stack.slot() >= 10 && stack.slot() <= 30
                    && stack.slot() % 9 >= 1 && stack.slot() % 9 <= 3 && stack.count() > 0
                    && stack.name().strip().equals(input.name()));
            materials.add(new Material(item, input.perCraft(), !grid));
            input.have().ifPresent(n -> owned.put(item, n));
        }
        return new Saved(new Recipe(new Item(reading.item(), reading.itemId()), reading.perCraft(),
                List.copyOf(materials), reading.locked()), now, Map.copyOf(owned));
    }

    /** Whether the recipe page of this id said it is not unlocked, when it was last open. */
    boolean lockedId(String key) {
        return byId(key).filter(Recipe::locked).isPresent();
    }

    /** Ids whose recipe page said it is not unlocked, when it was last open. */
    Set<String> locked() {
        var ids = new HashSet<String>();
        for (var saved : recipes.values()) {
            if (saved.recipe().locked()) saved.recipe().item().id().ifPresent(id -> ids.add(id.toUpperCase(Locale.ROOT)));
        }
        return ids;
    }

    int size() {
        return recipes.size();
    }

    /** The recipes this profile has opened. */
    List<Recipe> seen() {
        return recipes.values().stream().map(Saved::recipe).toList();
    }

    /** What keeps this item locked, "Ice X · 70.8%" or nothing more than that it is. Empty when nothing says so. */
    Optional<String> lock(String name) {
        var opened = recipes.get(name.toLowerCase(Locale.ROOT));
        if (opened != null) return opened.recipe().locked() ? Optional.of(unlock(name).map(Unlock::label).orElse("")) : Optional.empty();
        return unlock(name).filter(u -> u.percent().orElse(100) < 100).map(Unlock::label);
    }

    boolean save(Saved saved) {
        var old = recipes.put(saved.recipe().item().name().toLowerCase(Locale.ROOT), saved);
        if (size() > RECIPES) {
            recipes.remove(recipes.entrySet().stream().min(Comparator.comparingLong(e -> e.getValue().seen()))
                    .orElseThrow().getKey());
        }
        return old == null || !old.recipe().equals(saved.recipe());
    }

    /**
     * What a page said holds until the player gets there. A page locked while every known need was already met stays:
     * then the page knows something the table does not.
     *
     * @return whether something changed, also what a page waits for
     */
    boolean reached(PlayerProgress now) {
        boolean changed = unlocks.values().removeIf(u -> u.percent().orElse(100) < 100
                && Optional.ofNullable(now.collections().get(u.collection()))
                        .filter(c -> c.tier() >= CollectionProgress.number(u.tier())).isPresent());
        for (var entry : recipes.entrySet()) {
            var page = entry.getValue();
            var r = page.recipe();
            if (!r.locked()) continue;
            boolean met = met(r.item().id().orElse("").toUpperCase(Locale.ROOT), now);
            if (met != page.waiting()) continue;
            if (met) r = new Recipe(r.item(), r.output(), r.materials(), false, r.forge(), r.coins());
            entry.setValue(new Saved(r, page.seen(), page.owned(), !met));
            changed = true;
        }
        return changed;
    }

    /** This book, or a copy with what the player has reached since. */
    CraftPlanBook after(PlayerProgress now) {
        var copy = observations();
        return copy.reached(now) ? copy : this;
    }

    private static boolean met(String id, PlayerProgress progress) {
        var needs = CraftNeeds.of(id, progress);
        return !needs.isEmpty() && AccessoryNeed.worst(needs) == AccessoryNeed.State.MET;
    }

    void replace(String collection, List<Unlock> rewards) {
        readCollections.add(collection);
        unlocks.values().removeIf(u -> collection.equalsIgnoreCase(u.collection()));
        rewards.forEach(this::put);
    }

    private void put(Unlock u) {
        unlocks.put(u.recipe().toLowerCase(Locale.ROOT), u);
        if (unlocks.size() > UNLOCKS) unlocks.remove(unlocks.keySet().iterator().next());
    }

    void include(CraftPlanBook pending) {
        pending.recipes.values().forEach(this::save);
        for (String collection : pending.readCollections) {
            replace(collection, pending.unlocks.values().stream().filter(u -> collection.equalsIgnoreCase(u.collection())).toList());
        }
    }

    Optional<Unlock> unlock(String name) {
        return Optional.ofNullable(unlocks.get(name.toLowerCase(Locale.ROOT)))
                .or(() -> unlocks.values().stream().filter(u -> u.plural() && u.covers(name)).findFirst());
    }

    private Optional<Recipe> byId(String id) {
        return recipes.values().stream().map(Saved::recipe)
                .filter(r -> r.item().id().filter(id::equalsIgnoreCase).isPresent()).findFirst();
    }

    Optional<Recipe> resolve(String query, Function<String, Optional<String>> lookup) {
        return byId(query).or(() -> Optional.ofNullable(recipes.get(query.toLowerCase(Locale.ROOT))).map(Saved::recipe))
                .or(() -> lookup.apply(query).flatMap(this::byId))
                .or(() -> catalogue.apply(ShoppingListBook.keyOf(query)).or(() -> lookup.apply(query).flatMap(catalogue))
                        .map(this::withUnlock));
    }

    /** The catalogue knows no locks, but a collection menu may have said how far this one is. */
    private Recipe withUnlock(Recipe r) {
        boolean ahead = unlock(r.item().name()).filter(u -> u.percent().orElse(100) < 100).isPresent();
        return ahead ? new Recipe(r.item(), r.output(), r.materials(), true, r.forge(), r.coins()) : r;
    }

    record Count(long amount, long seen) {}

    static Optional<Count> count(Saved saved, Item item, boolean byId) {
        for (var entry : saved.owned().entrySet()) {
            var key = entry.getKey();
            if (byId ? item.id().isPresent() && key.id().filter(item.id().get()::equalsIgnoreCase).isPresent()
                    : item.name().equalsIgnoreCase(key.name())) {
                return Optional.of(new Count(entry.getValue(), saved.seen()));
            }
        }
        return Optional.empty();
    }

    Optional<Count> latest(Item item) {
        for (boolean byId : List.of(true, false)) {
            var found = recipes.values().stream().flatMap(s -> count(s, item, byId).stream())
                    .max(Comparator.comparingLong(Count::seen));
            if (found.isPresent()) return found;
        }
        return Optional.empty();
    }

    // One label per entry. Game names and progress are single lines. A final marker catches truncation.
    Map<String, String> encode() {
        var labels = new LinkedHashMap<String, String>();
        labels.put("recipes", Integer.toString(size()));
        labels.put("unlocks", Integer.toString(unlocks.size()));
        int index = 0;
        for (var saved : recipes.values()) {
            var r = saved.recipe();
            var fields = new ArrayList<>(List.of(r.item().name(), r.item().id().orElse(""),
                    "" + r.output(), saved.waiting() ? "waiting" : "" + r.locked(), "" + saved.seen(), "" + r.materials().size()));
            for (var m : r.materials()) {
                fields.addAll(List.of(m.item().name(), m.item().id().orElse(""), "" + m.perCraft(),
                        "" + m.derived(), "" + saved.owned().getOrDefault(m.item(), -1L)));
            }
            fields.add("end");
            labels.put("recipe." + index++, String.join("\n", fields));
        }
        index = 0;
        for (var u : unlocks.values()) {
            labels.put("unlock." + index++, String.join("\n", u.recipe(), u.collection(), u.tier(),
                    "" + u.percent().orElse(-1), u.progress(), "" + u.plural(), "end"));
        }
        return labels;
    }

    static CraftPlanBook decode(Function<String, Optional<String>> labels) {
        var book = new CraftPlanBook();
        read(labels, "recipe", RECIPES, fields -> {
            var item = fields.item();
            int output = Math.toIntExact(fields.number(1));
            String lock = fields.text();
            boolean waiting = lock.equals("waiting");
            boolean locked = waiting || Fields.flag(lock);
            long seen = fields.number(0);
            long size = fields.number(1);
            var materials = new ArrayList<Material>();
            var owned = new LinkedHashMap<Item, Long>();
            for (int i = 0; i < size; i++) {
                var input = fields.item();
                materials.add(new Material(input, fields.number(1), fields.flag()));
                long have = fields.number(-1);
                if (have >= 0) owned.put(input, have);
            }
            fields.end();
            book.save(new Saved(new Recipe(item, output, List.copyOf(materials), locked), seen, Map.copyOf(owned), waiting));
        });
        read(labels, "unlock", UNLOCKS, fields -> {
            String name = fields.text(), collection = fields.text(), tier = fields.text();
            double percent = Double.parseDouble(fields.text());
            if (percent != -1 && !(percent >= 0 && percent <= 100)) return;
            var unlock = new Unlock(name, collection, tier, percent == -1 ? OptionalDouble.empty() : OptionalDouble.of(percent),
                    percent == 100, fields.lines().next(), fields.flag());
            fields.end();
            book.put(unlock);
        });
        return book;
    }

    private static void read(Function<String, Optional<String>> labels, String key, int cap,
                             java.util.function.Consumer<Fields> load) {
        int size;
        try {
            size = Integer.parseInt(labels.apply(key + "s").orElse("0"));
        } catch (RuntimeException invalid) {
            return;
        }
        for (int i = 0; i < Math.min(size, cap); i++) {
            try {
                load.accept(new Fields(labels.apply(key + "." + i).orElseThrow().lines().iterator()));
            } catch (RuntimeException invalid) {
                // Keep the other entries if a label was damaged.
            }
        }
    }

    private record Fields(Iterator<String> lines) {
        String text() {
            String value = lines.next();
            if (value.isBlank()) throw new IllegalArgumentException();
            return value;
        }

        Item item() {
            return new Item(text(), Optional.of(lines.next()).filter(s -> !s.isBlank()));
        }

        long number(long min) {
            long n = Long.parseLong(text());
            if (n < min) throw new IllegalArgumentException();
            return n;
        }

        boolean flag() {
            return flag(text());
        }

        static boolean flag(String text) {
            return switch (text) {
                case "true" -> true;
                case "false" -> false;
                default -> throw new IllegalArgumentException();
            };
        }

        void end() {
            if (!text().equals("end") || lines.hasNext()) throw new IllegalArgumentException();
        }
    }
}
