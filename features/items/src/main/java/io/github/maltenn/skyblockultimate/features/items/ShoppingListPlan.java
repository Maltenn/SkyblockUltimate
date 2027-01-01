package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.util.*;
import java.util.function.Function;

import static io.github.maltenn.skyblockultimate.features.items.ShoppingListBook.*;

record ShoppingListPlan(List<Target> targets, List<Leaf> leaves, List<String> errors,
                        long units, double progress, double instant, double order, boolean orders, boolean npc) {
    /**
     * Something to craft or forge on the way, or the target itself.
     *
     * @param now everything it takes is at hand, so nothing has to be bought or made before it
     */
    record Step(String key, String name, long batches, boolean forge, boolean now) {}

    record Target(Goal goal, String name, RecipePlan plan, List<String> details, double saving, List<Step> steps) {
        boolean ready() { return plan.rawMissing().isEmpty(); }
        boolean done() { return ready() && plan.crafts().isEmpty() && left() == 0; }
        long left() { return goal.amount() - plan.reserved().getOrDefault(goal.key(), 0L); }
    }

    /**
     * @param stored where a storage page last held some of it, empty when none did. It is not counted as in hand.
     * @param place where it comes from without a market, empty when unknown or not asked
     */
    record Leaf(String key, String name, long units, CraftPlanner.Stock stock, ShoppingListPrice price, String stored, String place) {
        Leaf(String key, String name, long units, CraftPlanner.Stock stock, ShoppingListPrice price, String stored) {
            this(key, name, units, stock, price, stored, "");
        }

        Leaf(String key, String name, long units, CraftPlanner.Stock stock, ShoppingListPrice price) {
            this(key, name, units, stock, price, "");
        }

        double total(boolean orders) {
            double value = units * price.unit(orders);
            return value > 0 && Double.isFinite(value) ? value : -1;
        }
    }

    /** The same list, each material with the place this says. */
    ShoppingListPlan withPlaces(Function<String, String> place) {
        return new ShoppingListPlan(targets, leaves.stream().map(leaf -> new Leaf(leaf.key(), leaf.name(), leaf.units(), leaf.stock(),
                leaf.price(), leaf.stored(), place.apply(leaf.key()))).toList(), errors, units, progress, instant, order, orders, npc);
    }

    double cost() { return orders ? order : instant; }
    /** Something on the list costs another currency than coins. */
    boolean shops() { return leaves.stream().anyMatch(leaf -> leaf.price().shop().isPresent()); }
    long ready() { return targets.stream().filter(Target::ready).count(); }
    Leaf find(String key) {
        for (var leaf : leaves) if (leaf.key().equals(key)) return leaf;
        return null;
    }

    // RecipePlan only queries the keys it visits. Resolve name-only sack entries lazily too.
    static final class Pool extends AbstractMap<String, Long> {
        private final Map<String, Long> remaining = new HashMap<>();
        private final Function<String, CraftPlanner.Stock> stock;

        Pool(Function<String, CraftPlanner.Stock> stock) { this.stock = stock; }

        @Override public Long get(Object key) {
            return remaining.computeIfAbsent((String) key, k -> stock.apply(k).amount());
        }

        @Override public Set<Entry<String, Long>> entrySet() { return remaining.entrySet(); }

        void reserve(String key, long count) { remaining.put(key, get(key) - count); }
    }

    private static final Set<RecipeKind> KINDS = Set.of(RecipeKind.CRAFTING, RecipeKind.FORGE);

    /** "Craft 3× Enchanted Bread", or "Forge 2× Refined Diamond · 8h each". */
    private static String step(Recipe recipe, long batches, String name, ForgeTime forge) {
        if (recipe == null || recipe.kind() != RecipeKind.FORGE) return "Craft " + batches + "× " + name;
        String time = recipe.time().filter(t -> !t.isZero()).map(forge::duration)
                .map(t -> " · " + SkyblockCalendar.countdown(t) + (batches > 1 ? " each" : "")).orElse("");
        return "Forge " + batches + "× " + name + time;
    }

    record Inputs(Recipes recipes, Prices prices, CraftCosts costs, Function<String, CraftPlanner.Stock> stock,
                  boolean orders, int depth, Function<String, String> stored, boolean craft, ForgeTime forge) {
        /** @param craft make whatever has a recipe, also where buying it finished is cheaper */
        Inputs {}

        Inputs(Recipes recipes, Prices prices, CraftCosts costs, Function<String, CraftPlanner.Stock> stock,
               boolean orders, int depth, Function<String, String> stored) {
            this(recipes, prices, costs, stock, orders, depth, stored, false, ForgeTime.NORMAL);
        }

        /** Without a price of its own the search has to take the recipe. */
        private boolean made(String key) {
            return craft && recipes.producing(key).stream().anyMatch(r -> KINDS.contains(r.kind()) && !r.inputs().isEmpty());
        }

        private static List<Step> steps(RecipePlan plan, Map<String, Recipe> makers, Map<String, String> outputs, Prices prices) {
            var made = new HashSet<String>();
            plan.crafts().keySet().forEach(id -> made.add(outputs.getOrDefault(id, id)));
            var steps = new ArrayList<Step>();
            plan.crafts().forEach((id, batches) -> {
                var recipe = makers.get(id);
                String key = outputs.getOrDefault(id, id);
                boolean now = recipe != null && recipe.inputs().stream()
                        .noneMatch(i -> plan.rawMissing().containsKey(i.key()) || made.contains(i.key()));
                steps.add(new Step(key, name(prices, key), batches, recipe != null && recipe.kind() == RecipeKind.FORGE, now));
            });
            return List.copyOf(steps);
        }

        Inputs(Recipes recipes, Prices prices, CraftCosts costs, Function<String, CraftPlanner.Stock> stock,
               boolean orders, int depth) {
            this(recipes, prices, costs, stock, orders, depth, key -> "");
        }

        ShoppingListPlan plan(ShoppingListBook book) {
            var pool = new Pool(stock);
            var quotes = new HashMap<String, ShoppingListPrice>();
            var outputs = new HashMap<String, String>();
            var makers = new HashMap<String, Recipe>();
            var missing = new LinkedHashMap<String, Long>();
            var targets = new ArrayList<Target>();
            var errors = new ArrayList<>(book.errors());
            boolean npc = prices.valuation() == Valuation.NPC;
            double reserved = 0;
            long units = 0;
            for (var goal : book.goals()) {
                String label = name(prices, goal.key());
                try {
                    var comparison = RecipePlan.compare(recipes, goal.key(), goal.amount(), pool,
                            id -> {
                                double unit = quotes.computeIfAbsent(id, k -> {
                                    for (var r : recipes.producing(k)) {
                                        outputs.put(r.id(), k);
                                        makers.put(r.id(), r);
                                    }
                                    return ShoppingListPrice.read(prices, recipes, k);
                                }).unit(orders);
                                return made(id) ? -1 : unit;
                            }, depth, KINDS);
                    RecipePlan plan = comparison.plan();
                    if (comparison.overflow() && plan.craftCost() < 0) throw new ArithmeticException();
                    long next = units;
                    for (long n : plan.rawMissing().values()) next = Math.addExact(next, n);
                    var details = new ArrayList<String>();
                    plan.crafts().forEach((id, batches) -> details.add(step(makers.get(id), batches,
                            name(prices, outputs.getOrDefault(id, id)), forge)));
                    plan.rawMissing().forEach((id, count) -> details.add(count + "× " + name(prices, id)));
                    double saving = -1;
                    if (!npc && comparison.productionCost() > 0 && plan.rawMissing().containsKey(goal.key())) {
                        var route = quotes.get(goal.key()).route() == ShoppingListPrice.Route.AUCTION
                                ? CraftQuote.Route.AUCTION
                                : orders ? CraftQuote.Route.BUY_ORDER : CraftQuote.Route.INSTANT_BUY;
                        // CraftCosts may use a different buy mode or an unadjusted order price.
                        long left = plan.rawMissing().get(goal.key());
                        double paid = costs.quote(goal.key()).filter(q -> q.route() == route)
                                .or(() -> costs.direct(goal.key())).filter(q -> q.route() == route)
                                .map(q -> q.unitCost() * left).filter(n -> Math.abs(n - plan.buyCost()) < 0.001)
                                .orElse(plan.buyCost());
                        saving = comparison.productionCost() - paid;
                    }
                    targets.add(new Target(goal, label, plan, List.copyOf(details), saving,
                            steps(plan, makers, outputs, prices)));
                    units = next;
                    plan.reserved().forEach(pool::reserve);
                    for (long count : plan.reserved().values()) reserved += count;
                    plan.rawMissing().forEach((id, count) -> missing.merge(id, count, Math::addExact));
                } catch (ArithmeticException overflow) {
                    errors.add(label + ": amount too large");
                }
            }
            var leaves = new ArrayList<Leaf>();
            missing.forEach((id, count) -> leaves.add(new Leaf(id, name(prices, id), count,
                    stock.apply(id), quotes.get(id), stored.apply(id))));
            leaves.sort(Comparator.comparingDouble((Leaf l) -> l.total(orders)).reversed().thenComparing(Leaf::name));
            return new ShoppingListPlan(List.copyOf(targets), List.copyOf(leaves), List.copyOf(errors), units,
                    reserved > 0 ? reserved / (reserved + units) : 0,
                    errors.isEmpty() ? total(leaves, false) : -1, errors.isEmpty() ? total(leaves, true) : -1, orders, npc);
        }

        private static double total(List<Leaf> leaves, boolean orders) {
            double sum = 0;
            for (var leaf : leaves) {
                double value = leaf.total(orders);
                if (value >= 0) sum += value;
                else if (leaf.price().shop().isEmpty()) return -1;
            }
            return Double.isFinite(sum) && sum > 0 ? sum : -1;
        }
    }
}
