package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.features.items.AccessoryNeed.State;
import java.util.*;

/**
 * How to get from one tier of an accessory to another: ready made, or crafted out of what the market sells. Costs are
 * for one, in coins; -1 stands for one nobody knows. For one look at the market and at the player.
 */
final class AccessoryRoutes {
    private static final int DEPTH = 8;
    private static final Set<RecipeKind> KINDS = Set.of(RecipeKind.CRAFTING, RecipeKind.FORGE, RecipeKind.NPC_SHOP);
    /** Parts without a market that everybody can pick up. */
    private static final Set<String> FREE = Set.of("MILK_BUCKET", "LEAVES");
    private static final String HOTM = "Needs HotM ";

    /** @param place where to buy, as a player calls it */
    record Offer(double coins, String place) {}

    /**
     * @param parts what has to be bought or gathered for it
     * @param steps in the order to make them, the last one gives the accessory
     * @param keeps whether the tier the player has goes into it by crafting alone, which keeps its recombobulator
     */
    record Craft(double coins, Map<String, Long> parts, List<Recipe> steps, List<AccessoryNeed> needs, boolean keeps) {
        Recipe last() { return steps.getLast(); }
        boolean known() { return coins >= 0; }
        boolean blocked() { return AccessoryNeed.worst(needs) == State.MISSING; }

        /** What it is called: only a grid is crafted. */
        String word() {
            return switch (last().kind()) {
                case FORGE -> "Forge";
                case NPC_SHOP -> "Trade";
                default -> "Craft";
            };
        }
    }

    /**
     * @param offer the finished item, empty when nobody sells it
     * @param back what selling the tier it replaces brings, after fees. Crafting uses that tier up instead
     * @param craft the cheapest way to make it with what the player has unlocked, null without one
     * @param later a way that opens with a collection or level, null without one or when {@code craft} is as good
     * @param use what it takes to use it, however it was got
     */
    record Route(String from, String target, Optional<Offer> offer, double back, Craft craft, Craft later, List<AccessoryNeed> use) {
        double buying() { return offer.map(o -> Math.max(0, o.coins() - back)).orElse(-1.0); }
        boolean usable() { return AccessoryNeed.worst(use) != State.MISSING; }

        /** Whether making it is the cheaper way of those open now. */
        boolean crafting() {
            return craft != null && craft.known() && (offer.isEmpty() || craft.coins() <= buying());
        }

        /** The cheapest way open now, -1 without one that has a price. */
        double coins() { return crafting() ? craft.coins() : buying(); }

        /** The way to show: the one open now, else the one to work towards. */
        Craft shown() { return craft != null ? craft : later; }
    }

    private final Prices prices;
    private final Recipes recipes;
    private final ItemUpgrades items;
    private final AccessoryChains chains = AccessoryChains.bundled();
    private final PlayerProgress progress;
    private final OptionalLong mountain;
    private final long tax;
    private final double claim;
    final boolean npc;
    private final Map<String, Route> known = new HashMap<>();
    private final Map<String, Double> worth = new HashMap<>();
    private final Map<String, Recipe> served = new HashMap<>();

    AccessoryRoutes(Prices prices, Recipes recipes, ItemUpgrades items, PlayerProgress progress, OptionalLong mountain,
                    long tax, double claim) {
        this.prices = prices;
        this.recipes = recipes;
        this.items = items;
        this.progress = progress;
        this.mountain = mountain;
        this.tax = tax;
        this.claim = claim;
        npc = prices.valuation() == Valuation.NPC;
    }

    /** @param from the tier the player has, or null */
    Route route(String from, String target) {
        String key = from + ">" + target;
        var route = known.get(key);
        if (route == null) known.put(key, route = find(from, target));
        return route;
    }

    private Route find(String from, String target) {
        Set<String> locked = new HashSet<>();
        double back = from == null ? 0 : back(from, target);
        var craft = craft(from, target, Set.of(), back);
        Craft later = null;
        // Shut out what the player has not unlocked, one step at a time: a middle tier can still be bought.
        while (craft != null && craft.blocked()) {
            if (later == null || craft.known() && (!later.known() || craft.coins() < later.coins())) later = craft;
            boolean more = false;
            for (var step : craft.steps()) {
                String made = step.outputs().getFirst().key();
                if (AccessoryNeed.worst(needs(step)) == State.MISSING) more |= locked.add(made);
            }
            craft = more ? craft(from, target, locked, back) : null;
        }
        if (later != null && craft != null && craft.known() && (!later.known() || craft.coins() <= later.coins())) later = null;
        return new Route(from, target, offer(target), back, craft, later,
                items.needs(target).stream().map(need -> AccessoryNeed.use(need, progress, mountain)).toList());
    }

    /**
     * What the tier that is replaced brings. Never more than getting one costs or than the better tier does: a single
     * dear listing of something that nobody would buy at that price must not make the next tier look free.
     */
    private double back(String from, String target) {
        if (npc || items.soulbound(from).isPresent()) return 0;
        double sale = Math.max(0, CraftCost.sale(prices, tax, claim, from, 1));
        if (sale == 0) return 0;
        double made = worth.computeIfAbsent(from, id -> {
            var craft = craft(null, id, Set.of(), 0);
            return craft != null && craft.known() ? craft.coins() : Double.MAX_VALUE;
        });
        return Math.min(Math.min(sale, made), offer(target).map(Offer::coins).orElse(Double.MAX_VALUE));
    }

    /** Ready made: the cheapest of the Bazaar, the Auction House and a shop that takes coins. */
    Optional<Offer> offer(String id) {
        Offer best = null;
        for (var recipe : ways(id)) {
            if (recipe.kind() != RecipeKind.NPC_SHOP || !recipe.inputs().isEmpty() || recipe.coins() <= 0) continue;
            double each = (double) recipe.coins() / recipe.outputs().getFirst().count();
            if (best == null || each < best.coins()) best = new Offer(each, shop(recipe));
        }
        if (npc) return Optional.ofNullable(best);
        var bazaar = prices.bazaarBuy(id);
        if (bazaar.isPresent() && (best == null || bazaar.getAsDouble() < best.coins())) best = new Offer(bazaar.getAsDouble(), "Bazaar");
        var bin = bazaar.isPresent() ? OptionalDouble.empty() : prices.lowestBin(id);
        if (bin.isPresent() && (best == null || bin.getAsDouble() < best.coins())) best = new Offer(bin.getAsDouble(), "Auction House");
        return Optional.ofNullable(best);
    }

    /** What one costs, -1 without a price. */
    double cost(String id) {
        return offer(id).map(Offer::coins).orElse(!npc && FREE.contains(id) ? 1.0 : -1.0);
    }

    static String shop(Recipe recipe) {
        return recipe.where().map(name -> name.replaceFirst(" \\((?:Rift )?NPC\\)$", "")).orElse("Shop");
    }

    private Craft craft(String from, String target, Set<String> locked, double back) {
        Map<String, Long> have = from == null ? Map.of() : Map.of(from, 1L);
        var plan = RecipePlan.compare(new Open(locked), target, 1, have,
                key -> key.equals(target) ? -1 : cost(key), DEPTH, KINDS).plan();
        if (plan.crafts().isEmpty()) return null;
        var steps = plan.crafts().keySet().stream().map(served::get).toList();
        boolean used = from != null && plan.reserved().containsKey(from);
        // A tier that does not go into it is sold, like one that is replaced by buying.
        double coins = plan.craftCost() < 0 ? -1 : used ? plan.craftCost() : Math.max(0, plan.craftCost() - back);
        var needs = new LinkedHashSet<AccessoryNeed>();
        for (var step : steps) needs.addAll(needs(step));
        return new Craft(coins, plan.rawMissing(), steps, List.copyOf(needs),
                used && steps.stream().allMatch(step -> step.kind() == RecipeKind.CRAFTING));
    }

    private List<AccessoryNeed> needs(Recipe step) {
        var needs = new ArrayList<AccessoryNeed>();
        String made = step.outputs().getFirst().key();
        if (step.kind() == RecipeKind.CRAFTING) {
            chains.unlock(made).ifPresent(unlock -> needs.add(AccessoryNeed.collection(unlock, progress)));
            // A Slayer level opens the recipe and lets one use it.
            for (var need : items.needs(made)) if (need.type().equals("SLAYER")) needs.add(AccessoryNeed.use(need, progress, mountain));
        }
        step.requirement().filter(text -> text.startsWith(HOTM)).ifPresent(text -> needs.add(AccessoryNeed.mountain(
                Integer.parseInt(text.substring(HOTM.length()).replaceFirst("\\D.*", "")), mountain)));
        return needs;
    }

    private List<Recipe> ways(String id) {
        var found = recipes.producing(id);
        return found.isEmpty() ? chains.recipes(id) : found;
    }

    /**
     * The recipes worth a step of their own: tiers of accessories, and parts nobody sells. Everything else is bought
     * as it is, a list of forty raw materials helps nobody.
     */
    private final class Open implements Recipes {
        private final Set<String> locked;

        Open(Set<String> locked) { this.locked = locked; }

        @Override
        public List<Recipe> producing(String key) {
            boolean accessory = items.facts(key).filter(f -> f.category().equals("ACCESSORY") || f.category().equals("HATCESSORY")).isPresent();
            if (locked.contains(key) || !accessory && (npc || offer(key).isPresent())) return List.of();
            var open = ways(key).stream().filter(recipe -> !recipe.inputs().isEmpty()).toList();
            for (var recipe : open) served.put(recipe.id(), recipe);
            return open;
        }

        @Override public List<Recipe> using(String key) { return List.of(); }
        @Override public Collection<Recipe> all() { return List.of(); }
        @Override public List<Recipe> byKind(RecipeKind kind) { return List.of(); }
        @Override public int size() { return recipes.size(); }
        @Override public long version() { return recipes.version(); }
        @Override public boolean available() { return false; }
        @Override public void viewerKinds(Set<RecipeKind> kinds) {}
        @Override public boolean visible(RecipeKind kind) { return true; }
        @Override public long viewerVersion() { return 0; }
        @Override public io.github.maltenn.skyblockultimate.api.event.Subscription load(java.util.function.Supplier<List<Recipe>> source) {
            throw new UnsupportedOperationException();
        }
    }
}
