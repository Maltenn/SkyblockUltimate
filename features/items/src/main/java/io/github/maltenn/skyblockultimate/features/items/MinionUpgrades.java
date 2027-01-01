package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.RecipePlan;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.PriorityQueue;

/**
 * What any minion tier costs from the recipe catalogue, opened before or not. The minion one tier
 * below counts as owned. Materials in sacks and inventory are free, also as a lower form that
 * compacts into what the recipe asks for. One instance per price, stock and setting change.
 */
final class MinionUpgrades {
    /** A price source beside those of the setting: what the materials would bring at an NPC. */
    static final String NPC_VALUE = "npc_value";
    private static final int DEPTH = 4;

    /** What the recipe asks for and how much of exactly that the player holds. */
    record Part(String key, long need, long have) {}

    /**
     * @param coins what is left to pay, empty without a price for some material
     * @param buy materials still missing, in their cheapest form
     * @param fee coins the NPC asks for
     * @param where the NPC, empty for a craft
     */
    record Upgrade(String minion, int tier, List<Part> parts, OptionalDouble coins, Map<String, Long> buy,
                   long fee, Optional<String> where) {
        boolean ready() { return buy.isEmpty(); }

        /** Share of the recipe's materials already held, for a ranking without coins. */
        double held() {
            return parts.stream().mapToDouble(p -> Math.min(1, (double) p.have() / p.need())).average().orElse(1);
        }
    }

    /** Every craft up to a goal, cheapest first. */
    record Path(List<Upgrade> steps, double coins, boolean complete) {}

    static final Comparator<Upgrade> CHEAPEST = Comparator.comparing((Upgrade u) -> !u.ready())
            .thenComparingDouble(u -> u.coins().orElse(Double.POSITIVE_INFINITY))
            .thenComparing(Comparator.comparingDouble(Upgrade::held).reversed())
            .thenComparing(Upgrade::minion);

    private final Recipes recipes;
    private final Prices prices;
    private final String source;
    private final MinionStock stock;
    private final Map<String, Double> units = new HashMap<>();
    private final Map<String, Optional<Upgrade>> known = new HashMap<>();

    private final CraftAccess access;
    private Map<String, Integer> lastNext;
    private int lastCrafts;
    private Path lastPath;

    MinionUpgrades(Recipes recipes, Prices prices, String source, MinionStock stock) {
        this(recipes, prices, source, stock, null);
    }

    MinionUpgrades(Recipes recipes, Prices prices, String source, MinionStock stock, CraftAccess access) {
        this.access = access;
        this.recipes = recipes;
        this.prices = prices;
        this.source = source;
        this.stock = stock;
    }

    Optional<Upgrade> upgrade(String minion, int tier) {
        return known.computeIfAbsent(minion + " " + tier, ignored -> plan(minion, tier, stock.fork()));
    }

    /** @param found the first tier is no craft, so its price is not in here */
    record Total(double coins, boolean found) {}

    /** What a minion costs from nothing up to a tier, empty when a price is missing. */
    Optional<Total> total(MinionTable.Minion minion, int tier) {
        double total = 0;
        boolean found = false;
        for (int i = 1; i <= tier; i++) {
            var step = upgrade(minion.name(), i);
            var cost = step.map(Upgrade::coins).orElse(OptionalDouble.empty());
            if (i == 1 && tier > 1 && step.isEmpty()) found = true;
            // The first tier asks for a wooden tool and a few raw items. A missing price there changes nothing.
            else if (cost.isEmpty() && (i > 1 || tier == 1)) return Optional.empty();
            total += cost.orElse(0);
        }
        return Optional.of(new Total(total, found));
    }

    /** The cheapest crafts that bring this many new minions, spending the held materials once. */
    Path path(Map<String, Integer> next, int crafts) {
        if (lastPath == null || crafts != lastCrafts || !next.equals(lastNext)) {
            lastNext = Map.copyOf(next);
            lastCrafts = crafts;
            lastPath = search(next, crafts);
        }
        return lastPath;
    }

    private Path search(Map<String, Integer> next, int crafts) {
        var spent = stock.fork();
        var queue = new PriorityQueue<Upgrade>(CHEAPEST);
        next.forEach((minion, tier) -> {
            if (tier < 12) upgrade(minion, tier).ifPresent(queue::add);
        });
        var steps = new ArrayList<Upgrade>();
        double total = 0;
        while (steps.size() < crafts && !queue.isEmpty()) {
            var cheapest = queue.poll();
            // Earlier crafts may have used what made this one cheap.
            var fresh = spent.fork();
            var now = plan(cheapest.minion(), cheapest.tier(), fresh).orElseThrow();
            if (!queue.isEmpty() && CHEAPEST.compare(now, queue.peek()) > 0 && !same(now, cheapest)) {
                queue.add(now);
                continue;
            }
            if (now.coins().isEmpty()) break;
            spent = fresh;
            steps.add(now);
            total += now.coins().getAsDouble();
            if (now.tier() < 11) plan(now.minion(), now.tier() + 1, spent.fork()).ifPresent(queue::add);
        }
        return new Path(List.copyOf(steps), total, steps.size() == crafts);
    }

    private static boolean same(Upgrade a, Upgrade b) {
        return a.coins().equals(b.coins()) && a.buy().equals(b.buy());
    }

    /** What an amount of one material costs after the held ones, for a requirement read from a menu. */
    OptionalDouble cost(String key, long count) {
        if (key.isEmpty()) return OptionalDouble.empty();
        return coins(material(key, count, stock.fork(), new HashMap<>()));
    }

    /** What an item costs to make, never what one brings as it is. Empty when something in it has no price. */
    OptionalDouble crafted(String key) {
        double best = -1;
        for (Recipe recipe : recipes.producing(key)) {
            if (recipe.kind() != RecipeKind.CRAFTING && recipe.kind() != RecipeKind.FORGE) continue;
            double total = recipe.coins();
            for (var input : recipe.inputs()) {
                var cost = cost(input.key(), input.count());
                total = total < 0 || cost.isEmpty() ? -1 : total + cost.getAsDouble();
            }
            if (total >= 0 && (best < 0 || total < best)) best = total;
        }
        return best < 0 ? OptionalDouble.empty() : OptionalDouble.of(best / Math.max(1, recipes.producing(key).getFirst().outputs().getFirst().count()));
    }

    long held(String key) { return key.isEmpty() ? 0 : stock.get(key); }

    private static OptionalDouble coins(double value) {
        return value >= 0 && Double.isFinite(value) ? OptionalDouble.of(value) : OptionalDouble.empty();
    }

    private Optional<Upgrade> plan(String name, int tier, MinionStock pool) {
        var minion = MinionTable.find(name).orElse(null);
        if (minion == null || tier > minion.tiers()) return Optional.empty();
        if (access != null && access.locked(minion.key(tier))) return Optional.empty();
        String below = minion.key(tier - 1);
        Upgrade best = null;
        MinionStock spent = null;
        for (Recipe recipe : recipes.producing(minion.key(tier))) {
            if (recipe.kind() != RecipeKind.CRAFTING && recipe.kind() != RecipeKind.NPC_SHOP) continue;
            var needs = new LinkedHashMap<String, Long>();
            for (var input : recipe.inputs()) needs.merge(input.key(), input.count(), Long::sum);
            needs.computeIfPresent(below, (key, count) -> count > 1 ? count - 1 : null);
            var attempt = pool.fork();
            var parts = new ArrayList<Part>();
            var buy = new LinkedHashMap<String, Long>();
            double total = recipe.coins();
            for (var need : needs.entrySet()) {
                parts.add(new Part(need.getKey(), need.getValue(), attempt.get(need.getKey())));
                double cost = material(need.getKey(), need.getValue(), attempt, buy);
                total = total < 0 || cost < 0 ? -1 : total + cost;
            }
            var found = new Upgrade(name, tier, List.copyOf(parts), coins(total),
                    Collections.unmodifiableMap(buy), recipe.coins(), recipe.where());
            if (best == null || CHEAPEST.compare(found, best) < 0) {
                best = found;
                spent = attempt;
            }
        }
        if (best != null) pool.replace(spent);
        return Optional.ofNullable(best);
    }

    /** Coins for a material, negative if unknown. Takes what is held and adds the rest to {@code buy}. */
    private double material(String key, long count, MinionStock pool, Map<String, Long> buy) {
        var plan = RecipePlan.plan(recipes, key, count, pool, this::unit, DEPTH);
        double cost = plan.craftCost();
        // An upgrade stone is an NPC exchange of materials, which a crafting plan does not enter.
        if (cost < 0 && plan.rawMissing().containsKey(key)) {
            for (Recipe shop : recipes.producing(key)) {
                if (shop.kind() != RecipeKind.NPC_SHOP || shop.inputs().isEmpty()) continue;
                long times = Math.ceilDiv(count, shop.outputs().getFirst().count());
                var attempt = pool.fork();
                var rest = new LinkedHashMap<String, Long>();
                double total = (double) shop.coins() * times;
                for (var input : shop.inputs()) {
                    var part = RecipePlan.plan(recipes, input.key(), input.count() * times, attempt, this::unit, DEPTH);
                    attempt.use(part.reserved());
                    part.rawMissing().forEach((id, n) -> rest.merge(id, n, Long::sum));
                    total = total < 0 || part.craftCost() < 0 ? -1 : total + part.craftCost();
                }
                if (total >= 0) {
                    pool.replace(attempt);
                    rest.forEach((id, n) -> buy.merge(id, n, Long::sum));
                    return total;
                }
            }
        }
        pool.use(plan.reserved());
        plan.rawMissing().forEach((id, n) -> buy.merge(id, n, Long::sum));
        return cost;
    }

    private double unit(String key) {
        return units.computeIfAbsent(key, id -> {
            // Without a market a material is worth what an NPC would pay for it.
            if (source.equals(NPC_VALUE)) return prices.npcSell(id).orElse(-1);
            double best = prices.valuation() == Valuation.NPC ? -1
                    : MinionCosts.cost(id, 1, prices, source).orElse(-1);
            for (Recipe shop : recipes.producing(id)) {
                if (shop.kind() != RecipeKind.NPC_SHOP || !shop.inputs().isEmpty() || shop.coins() <= 0) continue;
                double coins = (double) shop.coins() / shop.outputs().getFirst().count();
                if (best < 0 || coins < best) best = coins;
            }
            // Raw ones for less than their share of what the enchanted item sells for at once are few: an offer for a
            // handful, or an NPC with its daily limit.
            var up = prices.valuation() == Valuation.NPC ? null : MinionFacts.up(id).orElse(null);
            if (best > 0 && up != null) best = Math.max(best, prices.bazaarSell(up.item()).orElse(0) / up.count());
            return best;
        });
    }
}
