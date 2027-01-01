package io.github.maltenn.skyblockultimate.core.price;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.price.CraftQuote.Route;
import java.util.*;

/** Cache only complete root searches. A subproblem depends on the path and remaining depth. */
public final class CraftGraph implements CraftCosts {
    private record Edge(long quantity, Node input) {}
    private record Node(CraftQuote quote, long yieldCount, List<Edge> edges) {
        Node uncertain() {
            var q = quote;
            if (q.rough()) return this;
            return new Node(new CraftQuote(q.key(), q.unitCost(), q.route(), q.recipeId(), q.parts(),
                    true, q.time(), q.requirement()), yieldCount, edges);
        }
    }
    private record Result(Node direct, Node production, Node best) {}
    private static final Result UNKNOWN = new Result(null, null, null);
    /** Only leads back to what is being made: no way at all, unlike a price nobody knows. */
    private static final Node LOOP = new Node(null, 0, List.of());
    private static final Result LOOPED = new Result(null, null, LOOP);
    private final Recipes recipes;
    private final Prices prices;
    private final Map<String, Result> memo = new HashMap<>();
    private boolean order;
    private boolean forge = true;
    private int depth = 6;
    private long stamp;
    private long catalogue;
    private Valuation valuation;

    public CraftGraph(Recipes recipes, Prices prices) {
        this.recipes = recipes;
        this.prices = prices;
    }

    public void configure(boolean order, int depth, boolean forge) {
        this.order = order;
        this.depth = Math.clamp(depth, 1, 10);
        this.forge = forge;
        invalidate();
    }

    public void invalidate() {
        memo.clear();
        stamp++;
    }

    public long version() {
        long current = recipes.version();
        var mode = prices.valuation();
        if (catalogue != current || valuation != mode) {
            catalogue = current;
            valuation = mode;
            invalidate();
        }
        return stamp;
    }

    private Result root(String key) {
        version();
        return memo.computeIfAbsent(key, k -> {
            var result = new Search().solve(k, depth);
            return result == LOOPED ? UNKNOWN : result;
        });
    }

    private static Optional<CraftQuote> view(Node node) {
        return node == null ? Optional.empty() : Optional.of(node.quote);
    }

    public Optional<CraftQuote> quote(String key) { return view(root(key).best); }
    public Optional<CraftQuote> production(String key) { return view(root(key).production); }
    public Optional<CraftQuote> direct(String key) { return view(root(key).direct); }

    private static Node cheaper(Node a, Node b) {
        return a == null || b != null && b.quote.unitCost() < a.quote.unitCost() ? b : a;
    }

    private static Node purchase(String key, double price, Route route) {
        if (!(price > 0) || !Double.isFinite(price)) return null;
        return new Node(new CraftQuote(key, price, route, Optional.empty(), List.of(), false,
                Optional.empty(), Optional.empty()), 1, List.of());
    }

    private Node market(String key) {
        if (valuation == Valuation.NPC) return null;
        var bazaar = order ? prices.bazaarSell(key) : prices.bazaarBuy(key);
        double bin = prices.purchaseBin(key).orElse(0);
        return cheaper(purchase(key, bazaar.orElse(0), order ? Route.BUY_ORDER : Route.INSTANT_BUY),
                purchase(key, bin, Route.AUCTION));
    }

    private final class Search {
        private final Set<String> path = new HashSet<>();
        private int remaining = 512;

        Result solve(String key, int levels) {
            if (--remaining < 0) return UNKNOWN;
            Node production = null;
            boolean incomplete = false;
            boolean looped = false;
            // Buying an ancestor back is not production, even if its bare resale price is higher.
            if (!path.add(key)) return LOOPED;
            Node direct = market(key);
            boolean expand = levels > 0;
            for (Recipe recipe : recipes.producing(key)) {
                boolean shop = recipe.kind() == RecipeKind.NPC_SHOP;
                if (recipe.kind() == RecipeKind.KAT_UPGRADE || !forge && recipe.kind() == RecipeKind.FORGE
                        || !expand && !(shop && recipe.inputs().isEmpty())) continue;
                Node candidate = price(key, recipe, levels, shop);
                if (candidate == null) incomplete = true;
                else if (candidate == LOOP) looped = true;
                else {
                    production = cheaper(production, candidate);
                    if (shop) direct = cheaper(direct, candidate);
                }
                if (remaining < 0) break;
            }
            path.remove(key);
            if (incomplete && production != null) production = production.uncertain();
            Node best = cheaper(direct, production);
            if (best == null && looped && !incomplete) return LOOPED;
            if (incomplete && best != null) best = best.uncertain();
            return new Result(direct, production, best);
        }

        private Node price(String key, Recipe recipe, int levels, boolean shop) {
            long output = 0;
            for (var stack : recipe.outputs()) if (stack.key().equals(key)) output += stack.count();
            if (output <= 0) return null;
            double total = recipe.coins();
            boolean rough = false;
            var quantities = new LinkedHashMap<String, Long>();
            for (var input : recipe.inputs()) quantities.merge(input.key(), input.count(), Math::addExact);
            var edges = new ArrayList<Edge>();
            var parts = new ArrayList<CraftQuote.Part>();
            for (var entry : quantities.entrySet()) {
                Node input = solve(entry.getKey(), levels - 1).best;
                if (input == null || input == LOOP) return input;
                var q = input.quote;
                long quantity = entry.getValue();
                edges.add(new Edge(quantity, input));
                total += q.unitCost() * quantity;
                rough |= q.rough();
                parts.add(new CraftQuote.Part(q.key(), (double) quantity / output, q.route(), q.unitCost()));
            }
            if (!(total > 0) || !Double.isFinite(total)) return null;
            return new Node(new CraftQuote(key, total / output, shop ? Route.NPC_SHOP : Route.CRAFT,
                    Optional.of(recipe.id()), parts, rough, recipe.time(), recipe.requirement()), output, edges);
        }
    }

    public Map<String, Long> rawMaterials(String key, long count) {
        if (count <= 0) return Map.of();
        Node node = root(key).best;
        if (node == null) return Map.of();
        var leaves = new LinkedHashMap<String, Long>();
        collect(node, count, leaves, new HashMap<>());
        return Collections.unmodifiableMap(leaves);
    }

    private static void collect(Node node, long count, Map<String, Long> leaves, Map<String, Long> surplus) {
        String key = node.quote.key();
        if (node.edges.isEmpty()) {
            leaves.merge(key, count, Math::addExact);
            return;
        }
        long needed = count - surplus.getOrDefault(key, 0L);
        long batches = needed <= 0 ? 0 : Math.ceilDiv(needed, node.yieldCount);
        surplus.put(key, needed <= 0 ? -needed : Math.floorMod(-needed, node.yieldCount));
        if (batches > 0) for (var edge : node.edges)
            collect(edge.input, Math.multiplyExact(batches, edge.quantity), leaves, surplus);
    }
}
