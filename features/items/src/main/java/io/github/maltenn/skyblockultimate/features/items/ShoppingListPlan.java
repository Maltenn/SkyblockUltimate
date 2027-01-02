package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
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

    record Target(Goal goal, String name, RecipePlan plan, List<String> details, double saving, List<Step> steps,
                  Optional<String> lock) {
        boolean ready() { return lock.isEmpty() && plan.rawMissing().isEmpty(); }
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
                  boolean orders, int depth, Function<String, String> stored, boolean craft, ForgeTime forge, CraftAccess access) {
        /** @param craft make whatever has a recipe, also where buying it finished is cheaper */
        Inputs {}

        Inputs(Recipes recipes, Prices prices, CraftCosts costs, Function<String, CraftPlanner.Stock> stock,
               boolean orders, int depth, Function<String, String> stored, boolean craft, ForgeTime forge) {
            this(recipes, prices, costs, stock, orders, depth, stored, craft, forge, new CraftAccess(PlayerProgress.NONE));
        }

        Inputs(Recipes recipes, Prices prices, CraftCosts costs, Function<String, CraftPlanner.Stock> stock,
               boolean orders, int depth, Function<String, String> stored) {
            this(recipes, prices, costs, stock, orders, depth, stored, false, ForgeTime.NORMAL);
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

        /** Shared by all goals. A price is read only after RecipePlan has used the available stock. */
        private final class Routes {
            final boolean npc = prices.valuation() == Valuation.NPC;
            final Map<String, ShoppingListPrice> quotes = new HashMap<>();
            final Map<String, String> outputs = new HashMap<>();
            final Map<String, Recipe> makers = new HashMap<>();
            final Map<String, String> locks = new HashMap<>();
            final Set<String> craftable = new HashSet<>();

            private ShoppingListPrice read(String key) {
                for (var r : recipes.producing(key)) {
                    outputs.put(r.id(), key);
                    makers.put(r.id(), r);
                    if (KINDS.contains(r.kind()) && !r.inputs().isEmpty()) craftable.add(key);
                }
                var price = ShoppingListPrice.read(prices, recipes, key);
                if (!craftable.contains(key)) return price;
                access.lock(key, name(prices, key)).ifPresent(reason -> locks.put(key, reason));
                return !npc && locks.containsKey(key) ? price.withShop(recipes, key, orders) : price;
            }

            double unit(String key) {
                return quotes.computeIfAbsent(key, this::read).unit(orders);
            }

            RecipePlan.Comparison compare(Goal goal, Pool pool, Set<String> excluded) {
                var available = new ShoppingRecipes(recipes, key -> {
                    if (npc || craft && key.equals(goal.key()) || unit(key) <= 0 || !locks.containsKey(key)) return false;
                    excluded.add(key);
                    return true;
                });
                return RecipePlan.compare(available, goal.key(), goal.amount(), pool, key -> {
                    double price = unit(key);
                    boolean force = craft && craftable.contains(key)
                            && (key.equals(goal.key()) || !locks.containsKey(key));
                    return force ? -1 : price;
                }, depth, KINDS);
            }

            /** Compare against the same stock before reserving it. Only name a lock on the cheaper route. */
            Optional<String> cheaper(Goal goal, Pool pool, Set<String> excluded, double cost) {
                if (excluded.isEmpty() || cost <= 0) return Optional.empty();
                var alternative = RecipePlan.compare(recipes, goal.key(), goal.amount(), pool, key -> {
                    double price = unit(key);
                    return craft && craftable.contains(key) ? -1 : price;
                }, depth, KINDS).plan();
                if (alternative.craftCost() < 0 || alternative.craftCost() >= cost) return Optional.empty();
                return alternative.crafts().keySet().stream().map(outputs::get).filter(excluded::contains)
                        .map(locks::get).filter(s -> !s.isEmpty()).findFirst();
            }

            Optional<String> lock(Goal goal, RecipePlan plan) {
                if (plan.reserved().getOrDefault(goal.key(), 0L) == goal.amount()) return Optional.empty();
                if (locks.containsKey(goal.key())) return Optional.of(locks.get(goal.key()));
                return plan.crafts().keySet().stream().map(outputs::get).map(locks::get).filter(Objects::nonNull).findFirst();
            }
        }

        ShoppingListPlan plan(ShoppingListBook book) {
            return plan(book, true);
        }

        ShoppingListPlan plan(ShoppingListBook book, boolean hudDetails) {
            var pool = new Pool(stock);
            var routes = new Routes();
            var missing = new LinkedHashMap<String, Long>();
            var targets = new ArrayList<Target>();
            var errors = new ArrayList<>(book.errors());
            double reserved = 0;
            long units = 0;
            for (var goal : book.goals()) {
                String label = name(prices, goal.key());
                try {
                    var excluded = new HashSet<String>();
                    var comparison = routes.compare(goal, pool, excluded);
                    RecipePlan plan = comparison.plan();
                    if (comparison.overflow() && plan.craftCost() < 0) throw new ArithmeticException();
                    long next = units;
                    for (long n : plan.rawMissing().values()) next = Math.addExact(next, n);
                    var details = new ArrayList<String>();
                    plan.crafts().forEach((id, batches) -> details.add(step(routes.makers.get(id), batches,
                            name(prices, routes.outputs.getOrDefault(id, id)), forge)));
                    plan.rawMissing().forEach((id, count) -> details.add(count + "× " + name(prices, id)));
                    var cheaper = hudDetails ? routes.cheaper(goal, pool, excluded, plan.craftCost()) : Optional.<String>empty();
                    cheaper.ifPresent(reason -> details.add("Cheaper once unlocked: " + reason));
                    // A goal that is best bought anyway needs no word about its recipe on the HUD.
                    boolean bought = hudDetails && plan.rawMissing().containsKey(goal.key()) && cheaper.isEmpty();
                    double saving = -1;
                    if (!routes.npc && comparison.productionCost() > 0 && plan.rawMissing().containsKey(goal.key())) {
                        var route = routes.quotes.get(goal.key()).route() == ShoppingListPrice.Route.AUCTION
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
                            steps(plan, routes.makers, routes.outputs, prices),
                            bought ? Optional.empty() : routes.lock(goal, plan)));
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
                    stock.apply(id), routes.quotes.get(id), stored.apply(id))));
            leaves.sort(Comparator.comparingDouble((Leaf l) -> l.total(orders)).reversed().thenComparing(Leaf::name));
            return new ShoppingListPlan(List.copyOf(targets), List.copyOf(leaves), List.copyOf(errors), units,
                    reserved > 0 ? reserved / (reserved + units) : 0,
                    errors.isEmpty() ? total(leaves, false) : -1, errors.isEmpty() ? total(leaves, true) : -1, orders, routes.npc);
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
