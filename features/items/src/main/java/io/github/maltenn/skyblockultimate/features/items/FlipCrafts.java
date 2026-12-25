package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.RecipeStack;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.features.items.FlipLedger.Lot;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Turns bought ingredients into what they were crafted into, so a sale of the product knows its cost. Nothing says
 * that a craft took place: it is concluded when more of an item is sold than was bought and its ingredients are in
 * stock. As much as the stock allows is covered, over several steps (coal to enchanted coal to enchanted blocks).
 *
 * @param ways how a product's id is crafted
 * @param id an item's id by its name
 * @param name an item's name by its id
 */
record FlipCrafts(Function<String, List<Way>> ways, Function<String, Optional<String>> id, Function<String, String> name) {
    private static final int DEPTH = 4;
    private static final long MOST = 1_000_000_000L;
    static final FlipCrafts NONE = new FlipCrafts(id -> List.of(), name -> Optional.empty(), id -> id);

    /** @param inputs ids and counts for one craft; the Forge may ask coins on top */
    record Way(long output, Map<String, Long> inputs, double coins) {
        Way(long output, Map<String, Long> inputs) { this(output, inputs, 0); }
    }

    /** @param left the stock without what was used, with leftovers of steps in between */
    private record Made(List<Lot> left, long amount, double cost, boolean approx) {}

    static FlipCrafts of(Recipes recipes, Prices prices) {
        return new FlipCrafts(id -> recipes.producing(id).stream()
                .filter(recipe -> (recipe.kind() == RecipeKind.CRAFTING && recipe.coins() == 0
                        || recipe.kind() == RecipeKind.FORGE) && !recipe.inputs().isEmpty())
                .map(recipe -> new Way(recipe.outputs().stream().filter(out -> out.key().equals(id))
                        .mapToLong(RecipeStack::count).sum(), recipe.inputs().stream()
                        .collect(Collectors.groupingBy(RecipeStack::key, Collectors.summingLong(RecipeStack::count))),
                        recipe.coins()))
                .filter(way -> way.output > 0).distinct().toList(),
                prices::idForName, id -> prices.nameForId(id).orElse(id));
    }

    /** Fills {@code lots} up to {@code amount} of the item as far as its ingredients are there. */
    void cover(List<Lot> lots, String item, long amount, long now) {
        long missing = amount - lots.stream().filter(lot -> lot.item().equals(item)).mapToLong(Lot::amount).sum();
        if (missing <= 0 || missing > MOST || lots.isEmpty()) return;
        String product = id.apply(item).orElse("");
        if (product.isEmpty()) return;
        var names = new HashMap<String, String>();
        for (var lot : lots) names.computeIfAbsent(lot.item(), lotName -> id.apply(lotName).orElse(""));
        Made best = null;
        int possible = 0;
        for (var way : ways.apply(product)) {
            long low = 0, high = crafts(way, missing);
            Made most = null;
            // More crafts need more of everything, so the largest number that still works is found by halving.
            while (low < high) {
                long middle = low + (high - low + 1) / 2;
                var made = craft(lots, way, middle, now, names, new HashSet<>(Set.of(product)), DEPTH);
                if (made == null) high = middle - 1;
                else {
                    low = middle;
                    most = made;
                }
            }
            if (most == null) continue;
            possible++;
            if (best == null || Math.min(missing, most.amount) > Math.min(missing, best.amount)
                    || Math.min(missing, most.amount) == Math.min(missing, best.amount) && unit(most) < unit(best)) best = most;
        }
        if (best == null) return;
        lots.clear();
        lots.addAll(best.left);
        lots.add(new Lot(item, best.amount, unit(best), now, best.approx || possible > 1));
    }

    private static double unit(Made made) { return made.cost / made.amount; }

    private static long crafts(Way way, long amount) { return (amount + way.output - 1) / way.output; }

    private Made craft(List<Lot> from, Way way, long crafts, long now, Map<String, String> names, Set<String> path, int depth) {
        var stock = new ArrayList<>(from);
        double cost = 0;
        boolean approx = false;
        for (var input : way.inputs.entrySet()) {
            if (input.getValue() > MOST / crafts) return null;
            long need = input.getValue() * crafts;
            for (int i = 0; i < stock.size() && need > 0; ) {
                var lot = stock.get(i);
                if (!input.getKey().equals(names.get(lot.item()))) {
                    i++;
                    continue;
                }
                long used = Math.min(need, lot.amount());
                need -= used;
                cost += used * lot.unit();
                approx |= lot.approx();
                if (used == lot.amount()) stock.remove(i);
                else stock.set(i++, new Lot(lot.item(), lot.amount() - used, lot.unit(), lot.at(), lot.approx()));
            }
            if (need == 0) continue;
            var step = depth > 1 ? step(stock, input.getKey(), need, now, names, path, depth - 1) : null;
            if (step == null) return null;
            stock = new ArrayList<>(step.left);
            cost += need * unit(step);
            approx |= step.approx;
            if (step.amount > need) {
                String made = name.apply(input.getKey());
                names.put(made, input.getKey());
                stock.add(new Lot(made, step.amount - need, unit(step), now, step.approx));
            }
        }
        return cost > 0 ? new Made(stock, crafts * way.output, cost + crafts * way.coins, approx) : null;
    }

    private Made step(List<Lot> stock, String product, long need, long now, Map<String, String> names, Set<String> path, int depth) {
        if (!path.add(product)) return null;
        try {
            for (var way : ways.apply(product)) {
                var made = craft(stock, way, crafts(way, need), now, names, path, depth);
                if (made != null) return made;
            }
            return null;
        } finally {
            path.remove(product);
        }
    }
}
