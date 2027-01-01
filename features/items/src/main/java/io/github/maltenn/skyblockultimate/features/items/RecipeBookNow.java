package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.ForgeTime;
import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
import io.github.maltenn.skyblockultimate.api.price.BazaarTax;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** What the inventory and the sacks allow to craft right now, with the parts to craft first when asked for. */
final class RecipeBookNow {
    /** A line of a list made for the player, here or in {@link RecipeBookProfit}. */
    interface Listed {
        Recipe recipe();

        /** How many of the item its name says. */
        long shown();

        List<String> lore();
    }

    enum Sort {
        PROFIT("Profit"), MINIONS("New minions"), NAME("Name");

        final String label;

        Sort(String label) { this.label = label; }

        Sort next() { return values()[(ordinal() + 1) % values().length]; }
    }

    /** How far the list looks. */
    enum Reach {
        READY("Only what is ready"), PARTS("With parts to craft first"), FORGE("With the Forge too");

        final String label;

        Reach(String label) { this.label = label; }

        Reach next() { return values()[(ordinal() + 1) % values().length]; }
    }

    /** @param profit over selling the materials, for all of them; NaN without a price */
    record Row(Recipe recipe, long times, double profit, boolean newMinion, boolean npc,
               List<String> first, ForgeTime time) implements Listed {
        @Override public long shown() { return times * recipe.outputs().getFirst().count(); }

        @Override public List<String> lore() {
            var lore = new ArrayList<String>();
            if (newMinion) lore.add("New minion tier");
            boolean forge = recipe.kind() == RecipeKind.FORGE;
            lore.add(times + (forge ? " in the Forge" : times == 1 ? " craft" : " crafts"));
            if (forge) {
                recipe.time().filter(t -> !t.isZero()).map(time::duration).ifPresent(own ->
                        lore.add(SkyblockCalendar.countdown(own) + (times == 1 ? "" : " each")));
                recipe.requirement().ifPresent(lore::add);
            }
            if (Double.isNaN(profit)) lore.add("No price");
            else lore.add((profit < 0 ? "Loses " : "Profit ") + Format.coins(Math.abs(profit)) + (npc ? ", NPC prices" : ""));
            lore.addAll(first);
            return lore;
        }
    }

    private RecipeBookNow() {}

    /** One row per item, its best recipe, in the order of the sort and then of the search. */
    static Map<String, Row> list(List<String> keys, RecipeBookDetails details, Sort sort) {
        return list(keys, details, sort, Reach.READY);
    }

    static Map<String, Row> list(List<String> keys, RecipeBookDetails details, Sort sort, Reach reach) {
        return list(keys, details, sort, reach, ForgeTime.of(details.values()));
    }

    static Map<String, Row> list(List<String> keys, RecipeBookDetails details, Sort sort, Reach reach, ForgeTime time) {
        var prices = details.prices();
        boolean npc = prices.valuation() == Valuation.NPC;
        long tax = BazaarTax.points(details.values());
        double claim = AuctionFees.claimRate(details.values());
        long purse = details.values().get(SkyblockValues.PURSE).orElse(0L);
        var stock = MinionStock.of(prices, details.values().get(SackStock.STOCK).orElse(null), details.inventory());
        var known = CraftedMinions.EMPTY;
        Set<String> crafted = null;
        if (details.trackers() != null && details.values().get(SkyblockValues.PROFILE_ID).isPresent()) {
            known = new MinionBook(details.trackers().tracker(Id.of("items.minion_helper"))).crafted();
            crafted = tiers(known);
        }
        var access = new CraftAccess(details.values(), details.trackers(), known, stock);
        // Parts can lie outside the search results. Include their keys before the first plan.
        var locked = new HashSet<String>();
        if (reach != Reach.READY) {
            for (var recipe : details.recipes().all()) {
                if (recipe.kind() != RecipeKind.CRAFTING && !(reach == Reach.FORGE && recipe.kind() == RecipeKind.FORGE)) continue;
                String id = recipe.outputs().getFirst().key().toUpperCase(Locale.ROOT);
                if (access.locked(id)) locked.add(id);
            }
        }
        var search = reach == Reach.READY ? null
                : new RecipeSteps(details.recipes(), stock::get, locked, reach == Reach.FORGE);
        var rows = new ArrayList<Map.Entry<String, Row>>();
        for (String key : keys) {
            if (access.locked(key.toUpperCase(Locale.ROOT))) continue;
            Row best = null;
            for (var recipe : details.recipes().producing(key)) {
                if (recipe.kind() != RecipeKind.CRAFTING
                        && (reach != Reach.FORGE || recipe.kind() != RecipeKind.FORGE) || recipe.inputs().isEmpty()) continue;
                var parts = RecipeSteps.parts(recipe);
                long paid = recipe.coins() == 0 ? Long.MAX_VALUE : purse / recipe.coins();
                long times = paid;
                for (var part : parts.entrySet()) {
                    if (times == 0) break;
                    times = Math.min(times, stock.get(part.getKey()) / part.getValue());
                }
                long worth = times;
                List<String> first = List.of();
                var plan = search == null ? null : search.most(recipe, paid);
                if (plan != null && plan.times() > times) {
                    times = plan.times();
                    parts = new LinkedHashMap<>(plan.used());
                    worth = 1;
                    first = RecipeSteps.lines(plan, time, part -> ShoppingListBook.name(prices, part));
                }
                if (times == 0) continue;
                var out = recipe.outputs().getFirst();
                double sale = CraftValue.best(prices, tax, claim, key, (double) times * out.count());
                double profit = sale <= 0 ? Double.NaN
                        : sale - CraftValue.materials(prices, tax, parts, worth) - (double) recipe.coins() * times;
                var row = new Row(recipe, times, profit, crafted != null && fresh(key, crafted), npc, first, time);
                if (best == null || worth(row) > worth(best)) best = row;
            }
            if (best != null) rows.add(Map.entry(key, best));
        }
        var byProfit = Comparator.comparingDouble((Map.Entry<String, Row> e) -> worth(e.getValue())).reversed();
        if (sort == Sort.PROFIT) rows.sort(byProfit);
        if (sort == Sort.MINIONS) {
            rows.sort(Comparator.comparing((Map.Entry<String, Row> e) -> !e.getValue().newMinion()).thenComparing(byProfit));
        }
        var result = new LinkedHashMap<String, Row>();
        rows.forEach(e -> result.put(e.getKey(), e.getValue()));
        return result;
    }

    private static double worth(Row row) {
        return Double.isNaN(row.profit()) ? Double.NEGATIVE_INFINITY : row.profit();
    }

    /** Ids of the tiers the crafted minions menu has shown as crafted, null before it was read. */
    private static Set<String> tiers(CraftedMinions known) {
        if (known.icons().isEmpty()) return null;
        var ids = new HashSet<String>();
        for (var icon : known.icons().values()) {
            MinionTable.find(icon.name()).ifPresent(minion -> {
                ids.add(minion.id());
                icon.crafted().forEach(tier -> ids.add(minion.key(tier)));
            });
        }
        return ids;
    }

    /** Only for a minion whose page was read: another one may be crafted already. */
    private static boolean fresh(String key, Set<String> crafted) {
        int split = key.lastIndexOf('_');
        return split > 0 && crafted.contains(key.substring(0, split)) && !crafted.contains(key);
    }
}
