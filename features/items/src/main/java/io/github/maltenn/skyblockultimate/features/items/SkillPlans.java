package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.features.items.SkillLevelFacts.Brew;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.function.Function;

/**
 * Every way to buy the XP that is missing, by coins for each XP: brews for Alchemy, Bazaar crafts for Carpentry. A way
 * takes only a small part of what is traded each day, so one that sells slowly takes many days instead of looking cheap.
 */
final class SkillPlans {
    static final String ALCHEMY = "Alchemy", CARPENTRY = "Carpentry";
    /** More crafts, or rounds of three bottles, than this are no way to a level. */
    static final int MOST = 5_000;
    /** Most vanilla recipes give none, and what gives less than this is not worth its click. */
    static final double LEAST = 4;
    /** What the mix may take. */
    static final int WEEK = 7;
    /** What takes longer than this at daily limits is left out. */
    private static final int MONTH = 30;
    /** A way with less than this part of the XP is not worth a line in the mix. */
    private static final double LITTLE = 0.05;
    private static final String WART = "NETHER_STALK", BOTTLE = "GLASS_BOTTLE";

    /**
     * One way, bought alone up to the goal.
     *
     * @param item what comes out; for a brew its ingredient
     * @param parts for one run, bought as they are
     * @param crafted parts made first, for one run
     * @param xp of one run, with Wisdom
     * @param runs crafts, or rounds of three bottles
     * @param day runs in one day, infinite without a limit, NaN when nobody knows the sales
     * @param today runs the coins were counted for
     * @param cost of one run
     * @param back coins of one run
     * @param npc sold to an NPC
     * @param lock the unlock the player lacks, null for none
     */
    record Plan(String item, String name, Brew brew, int level, int output, Map<String, Double> parts, Map<String, Double> crafted, double xp,
                long runs, double day, long today, double cost, double back, boolean npc, String lock) {
        double net() { return (cost - back) * runs; }
        double each() { return (cost - back) / xp; }
        boolean known() { return !Double.isNaN(day); }
        long days() { return Double.isInfinite(day) ? 1 : (long) Math.ceil(runs / day - 1e-9); }
        /** Nobody has shown yet that crafting a gemstone gives Carpentry XP; for a brew, whether two sources give the price. */
        boolean sure() {
            return brew == null ? !gem(item) && crafted.keySet().stream().noneMatch(Plan::gem) : brew.sure().contains(level);
        }
        private static boolean gem(String id) { return id.endsWith("_GEM"); }
        /** Clicks on Craft, with the parts made first. */
        double clicks() { return runs * (1 + crafted.values().stream().mapToDouble(Double::doubleValue).sum()); }
    }

    /** @param runs of this plan */
    record Share(Plan plan, long runs) {}

    /** Several ways that together reach the goal within a week, empty when one does it alone. */
    record Mix(List<Share> shares, double xp) {
        double net() { return shares.stream().mapToDouble(s -> (s.plan.cost - s.plan.back) * s.runs).sum(); }
    }

    final SkillMarket market;
    private final Recipes recipes;
    private final Function<String, String> names;
    private final Function<String, String> locks;

    /** @param locks what keeps a recipe locked by its item's id, null for nothing known */
    SkillPlans(SkillMarket market, Recipes recipes, Function<String, String> names, Function<String, String> locks) {
        this.market = market;
        this.recipes = recipes;
        this.names = names;
        this.locks = locks;
    }

    /** Cheapest first. */
    List<Plan> all(String skill, double xp, double wisdom) {
        if (xp <= 0) return List.of();
        double times = 1 + wisdom / 100;
        var plans = skill.equals(ALCHEMY) ? brews(xp, times) : crafts(xp, times);
        plans.removeIf(plan -> plan.clicks() > MOST || plan.known() && plan.days() > MONTH);
        // On Ironman most crafts lose nothing at all: then the one with the fewest clicks leads.
        plans.sort(Comparator.comparingLong((Plan plan) -> Math.round(plan.each() * 100)).thenComparingDouble(Plan::clicks).thenComparing(Plan::item));
        return plans;
    }

    private List<Plan> brews(double xp, double times) {
        var plans = new ArrayList<Plan>();
        for (var brew : SkillLevelFacts.BREWS) {
            Plan best = null;
            for (int more = 0; more < brew.coins().size(); more++) {
                double coins = brew.coins().get(more);
                if (Double.isNaN(coins)) continue;
                // A level whose price is confirmed beats one that may sell for less than a single page says.
                if (!brew.sure().isEmpty() && !brew.sure().contains(brew.first() + more)) continue;
                var parts = new LinkedHashMap<String, Double>();
                parts.put(brew.ingredient(), 1.0);
                if (more > 0) parts.put(SkillLevelFacts.GLOW.get(more), 1.0);
                if (!brew.water()) parts.put(WART, 1.0);
                parts.put(BOTTLE, (double) SkillLevelFacts.BOTTLES);
                int level = brew.first() + more;
                var plan = plan(brew.ingredient(), brew.potion() + " " + Format.roman(level), brew, level, SkillLevelFacts.BOTTLES, parts, Map.of(),
                        SkillLevelFacts.BOTTLES * brew.xp() * times, xp, coins, null);
                if (plan != null && (best == null || plan.each() < best.each())) best = plan;
            }
            if (best != null) plans.add(best);
        }
        return plans;
    }

    private List<Plan> crafts(double xp, double times) {
        var best = new HashMap<String, Plan>();
        for (var recipe : recipes.byKind(RecipeKind.CRAFTING)) {
            var out = recipe.outputs().getFirst();
            // Books are combined in an Anvil.
            if (out.key().startsWith("ENCHANTMENT_")) continue;
            double base = value(recipe);
            if (base * times < LEAST || xp / (base * times) > MOST) continue;
            var parts = new LinkedHashMap<String, Double>();
            var crafted = new LinkedHashMap<String, Double>();
            double extra = parts(recipe, parts, crafted);
            if (Double.isNaN(extra)) continue;
            var plan = plan(out.key(), names.apply(out.key()), null, 0, (int) out.count(), parts, crafted, (base + extra) * times, xp, Double.NaN,
                    locks.apply(out.key()));
            if (plan == null || plan.back() <= 0) continue;
            best.merge(out.key(), plan, (a, b) -> b.each() < a.each() ? b : a);
        }
        return new ArrayList<>(best.values());
    }

    /** Carpentry XP of a craft: a share of what an NPC pays for the ingredients. */
    private double value(Recipe recipe) {
        double sum = 0;
        for (var input : recipe.inputs()) sum += market.npcSell(input.key()) * input.count();
        return sum * SkillLevelFacts.rule("carpentry_percent") / 100;
    }

    /** Fills in what to buy. A part nobody sells is crafted first, one step deep. The XP of those crafts, or NaN. */
    private double parts(Recipe recipe, Map<String, Double> parts, Map<String, Double> crafted) {
        double extra = 0;
        for (var input : recipe.inputs()) {
            if (buyable(input.key())) {
                parts.merge(input.key(), (double) input.count(), Double::sum);
                continue;
            }
            Recipe first = null;
            for (var way : recipes.producing(input.key())) {
                if (way.kind() == RecipeKind.CRAFTING && !way.inputs().isEmpty()
                        && way.inputs().stream().allMatch(part -> buyable(part.key()) && !part.key().equals(recipe.outputs().getFirst().key()))) {
                    first = way;
                    break;
                }
            }
            if (first == null) return Double.NaN;
            double crafts = (double) input.count() / first.outputs().getFirst().count();
            for (var part : first.inputs()) parts.merge(part.key(), part.count() * crafts, Double::sum);
            crafted.merge(input.key(), crafts, Double::sum);
            double xp = value(first);
            if (xp >= LEAST) extra += xp * crafts;
        }
        return extra;
    }

    private boolean buyable(String id) { return !Double.isNaN(market.buy(id, 1)); }

    /** @param coins an NPC pays for all that comes out, NaN to sell it where it brings most */
    private Plan plan(String item, String name, Brew brew, int level, int output, Map<String, Double> parts, Map<String, Double> crafted, double xp, double goal,
                      double coins, String lock) {
        long runs = (long) Math.ceil(goal / xp - 1e-9);
        boolean npc = brew != null || market.toNpc(item);
        double day = brew != null ? NpcLimit.LIMIT / Math.max(1, coins) : market.demand(item) / output;
        for (var part : parts.entrySet()) {
            // Any shop has bottles, and they can be crafted from glass too.
            if (part.getKey().equals(BOTTLE)) continue;
            double most = market.supply(part.getKey()) / part.getValue();
            day = Double.isNaN(most) || Double.isNaN(day) ? Double.NaN : Math.min(day, most);
        }
        long today = Double.isNaN(day) ? runs : (long) Math.clamp(day, 1, runs);
        double cost = 0;
        for (var part : parts.entrySet()) cost += market.buy(part.getKey(), part.getValue() * today);
        if (Double.isNaN(cost)) return null;
        double back = brew != null ? coins : market.sell(item, (double) output * today) / today;
        return new Plan(item, name, brew, level, output, parts, crafted, xp, runs, day, today, cost / today, back, npc, lock);
    }

    /** The cheapest crafts, each only as much as a week takes, with what they share counted once. */
    Mix mix(List<Plan> plans, double xp) {
        var left = new HashMap<String, Double>();
        double npc = (double) NpcLimit.LIMIT * WEEK;
        var shares = new ArrayList<Share>();
        double missing = xp;
        for (var plan : plans) {
            if (missing <= 0) break;
            if (plan.lock() != null || !plan.known()) continue;
            double most = plan.day() * WEEK;
            for (var part : plan.parts().entrySet()) {
                most = Math.min(most, left.computeIfAbsent(part.getKey(), id -> market.supply(id) * WEEK) / part.getValue());
            }
            if (plan.npc()) most = Math.min(most, npc / plan.back());
            long runs = Math.min((long) Math.ceil(missing / plan.xp() - 1e-9), (long) Math.min(most, plan.runs()));
            if (runs < 1 || runs * plan.xp() < Math.min(missing, xp * LITTLE)) continue;
            for (var part : plan.parts().entrySet()) left.merge(part.getKey(), -part.getValue() * runs, Double::sum);
            if (plan.npc()) npc -= plan.back() * runs;
            shares.add(new Share(plan, runs));
            missing -= runs * plan.xp();
        }
        return new Mix(shares.size() < 2 ? List.of() : List.copyOf(shares), xp - Math.max(0, missing));
    }

    /** Seconds in front of the stands. */
    static long seconds(Plan plan, int stands) {
        int steps = 1 + (plan.brew().water() ? 0 : 1) + (plan.level() > plan.brew().first() ? 1 : 0);
        return Math.ceilDiv(plan.runs(), stands) * steps * SkillLevelFacts.rule("step_seconds");
    }

    /** What the same goal costs with more Wisdom, for the cheapest way that is certain. */
    OptionalDouble cheapest(String skill, double xp, double wisdom) {
        return all(skill, xp, wisdom).stream().filter(p -> p.lock() == null && p.sure() && p.known() && p.days() <= WEEK).mapToDouble(Plan::net).min();
    }
}
