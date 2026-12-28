package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.*;
import java.util.function.ToDoubleFunction;

/**
 * Out-of-pocket comparison for a quantity. Costs are -1 when unknown. Crafts are batch
 * counts by recipe id, in dependency order. Reserved stock excludes purchases and surplus.
 */
@Experimental
public record RecipePlan(Map<String, Long> crafts, Map<String, Long> rawMissing,
                         Map<String, Long> reserved, double buyCost, double craftCost) {
    public RecipePlan {
        crafts = Collections.unmodifiableMap(new LinkedHashMap<>(crafts));
        rawMissing = Collections.unmodifiableMap(new LinkedHashMap<>(rawMissing));
        reserved = Map.copyOf(reserved);
    }

    public boolean craftableNow() { return rawMissing.isEmpty() && craftCost == 0; }
    public boolean complete() { return buyCost >= 0 && craftCost >= 0; }

    public static RecipePlan plan(Recipes recipes, String key, long count, Map<String, Long> available,
                                  Prices prices) {
        return plan(recipes, key, count, available, k -> prices.bazaarBuy(k).orElse(-1), 6);
    }

    /** Nonpositive valuations mean unknown. Stock is never mutated, even for rejected routes. */
    public static RecipePlan plan(Recipes recipes, String key, long count, Map<String, Long> available,
                                  ToDoubleFunction<String> price, int depth) {
        return compare(recipes, key, count, available, price, depth).plan();
    }

    /** Best crafting alternative at the root, even if buying wins. Negative means unknown. */
    public record Comparison(RecipePlan plan, double productionCost, boolean overflow) {}

    /** Crafting recipes only. */
    public static Comparison compare(Recipes recipes, String key, long count, Map<String, Long> available,
                                     ToDoubleFunction<String> price, int depth) {
        return compare(recipes, key, count, available, price, depth, Set.of(RecipeKind.CRAFTING));
    }

    /** @param kinds which recipes may make an item. A Forge recipe counts like any other, its hours cost nothing. */
    public static Comparison compare(Recipes recipes, String key, long count, Map<String, Long> available,
                                     ToDoubleFunction<String> price, int depth, Set<RecipeKind> kinds) {
        if (count < 0) throw new IllegalArgumentException("Negative demand");
        var search = new Search(recipes, available, price, Set.copyOf(kinds));
        var state = new State();
        double direct = search.cost(key, Math.max(0, count - search.stock(key)));
        double chosen = search.visit(key, count, Math.clamp(depth, 0, 10), state);
        return new Comparison(new RecipePlan(state.crafts, state.missing, state.used, direct, chosen),
                search.productionCost, search.overflow);
    }

    private static final class State {
        Map<String, Long> crafts = new LinkedHashMap<>();
        Map<String, Long> missing = new LinkedHashMap<>();
        Map<String, Long> used = new HashMap<>();
        Map<String, Long> surplus = new HashMap<>();

        State fork() {
            var copy = new State();
            copy.crafts.putAll(crafts);
            copy.missing.putAll(missing);
            copy.used.putAll(used);
            copy.surplus.putAll(surplus);
            return copy;
        }
    }

    private static final class Search {
        final Recipes recipes;
        final Map<String, Long> available;
        final ToDoubleFunction<String> price;
        final Set<RecipeKind> kinds;
        final Set<String> path = new HashSet<>();
        int remaining = 1024;
        double productionCost = -1;
        boolean overflow;

        Search(Recipes recipes, Map<String, Long> available, ToDoubleFunction<String> price, Set<RecipeKind> kinds) {
            this.kinds = kinds;
            this.recipes = recipes;
            this.available = available;
            this.price = price;
        }

        long stock(String key) { return Math.max(0, available.getOrDefault(key, 0L)); }

        double cost(String key, long count) {
            if (count == 0) return 0;
            double total = price.applyAsDouble(key) * count;
            return total > 0 && Double.isFinite(total) ? total : -1;
        }

        double visit(String key, long count, int depth, State state) {
            long extra = Math.min(count, state.surplus.getOrDefault(key, 0L));
            if (extra > 0) state.surplus.merge(key, -extra, Math::addExact);
            count -= extra;
            long take = Math.min(count, stock(key) - state.used.getOrDefault(key, 0L));
            if (take > 0) state.used.merge(key, take, Math::addExact);
            count -= take;
            if (count == 0) return 0;

            double best = cost(key, count);
            State winner = null;
            if (depth > 0 && remaining-- > 0 && path.add(key)) {
                try {
                    for (var recipe : recipes.producing(key)) {
                        if (!kinds.contains(recipe.kind()) || recipe.inputs().isEmpty()) continue;
                        try {
                            var candidate = state.fork();
                            double value = expand(recipe, key, count, depth, candidate);
                            // Without prices nothing says that a block is cheaper than what it is made of.
                            if (value < 0 && unpacks(recipe, key)) continue;
                            if (path.stream().anyMatch(id -> candidate.missing.getOrDefault(id, 0L)
                                    > state.missing.getOrDefault(id, 0L))) continue;
                            if (path.size() == 1 && value >= 0 && (productionCost < 0 || value < productionCost))
                                productionCost = value;
                            if (best < 0 || (value >= 0 && value < best)) {
                                if (value < 0 && winner != null) continue;
                                winner = candidate;
                                best = value;
                            }
                        } catch (ArithmeticException tooLarge) {
                            overflow = true;
                            // An unrepresentable batch cannot be recommended.
                        }
                    }
                } finally {
                    path.remove(key);
                }
            }
            if (winner == null) state.missing.merge(key, count, Math::addExact);
            else {
                state.crafts = winner.crafts;
                state.missing = winner.missing;
                state.used = winner.used;
                state.surplus = winner.surplus;
            }
            return best;
        }

        /** Nine wheat out of a Hay Bale that is itself made of wheat: the bale would be what is missing. */
        boolean unpacks(Recipe recipe, String key) {
            String block = recipe.inputs().getFirst().key();
            long output = 0;
            for (var stack : recipe.outputs()) if (stack.key().equals(key)) output += stack.count();
            if (output <= 1 || !recipe.inputs().stream().allMatch(input -> input.key().equals(block))) return false;
            for (var packing : recipes.producing(block)) {
                if (kinds.contains(packing.kind()) && !packing.inputs().isEmpty()
                        && packing.inputs().stream().allMatch(input -> input.key().equals(key))) return true;
            }
            return false;
        }

        double expand(Recipe recipe, String key, long count, int depth, State state) {
            long output = 0;
            for (var stack : recipe.outputs())
                if (stack.key().equals(key)) output = Math.addExact(output, stack.count());
            long batches = Math.ceilDiv(count, output);
            var parts = new LinkedHashMap<String, Long>();
            for (var stack : recipe.inputs()) parts.merge(stack.key(), stack.count(), Math::addExact);
            double total = (double) recipe.coins() * batches;
            for (var part : parts.entrySet()) {
                long needed = Math.multiplyExact(batches, part.getValue());
                double amount = visit(part.getKey(), needed, depth - 1, state);
                total = total < 0 || amount < 0 ? -1 : total + amount;
            }
            state.crafts.merge(recipe.id(), batches, Math::addExact);
            long extra = Math.multiplyExact(batches, output) - count;
            if (extra > 0) state.surplus.merge(key, extra, Math::addExact);
            return Double.isFinite(total) ? total : -1;
        }
    }
}
