package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.util.*;

record RecipeBookDetails(Recipes recipes, Prices prices, CraftCosts costs, Settings settings,
                         Values values, InventoryQuery inventory, Trackers trackers) {
    private static final ValueKey<Boolean> MOLTEN_FORGE = ValueKey.of("mayor.perk.molten_forge.active", Boolean.class);

    /** Heart of the Mountain, read by the mining features. Unknown holds nothing back. */
    static final ValueKey<Long> HOTM = ValueKey.of("mining.hotm_tier", Long.class);
    private static final String NEEDS_HOTM = "Needs HotM ";

    RecipeBookDetails(Recipes recipes, Prices prices, CraftCosts costs, Settings settings, Values values,
                      InventoryQuery inventory) {
        this(recipes, prices, costs, settings, values, inventory, null);
    }

    private double unit(String key, String output) {
        if (prices.valuation() == Valuation.NPC) return prices.worthOf(key).orElse(-1);
        boolean order = settings.get(RecipeBook.PRICE).equals("order");
        var direct = ShoppingListPrice.read(prices, recipes, key).unit(order);
        if (direct > 0) return direct;
        return costs.quote(key).filter(q -> q.route() == CraftQuote.Route.NPC_SHOP
                || q.route() == CraftQuote.Route.CRAFT && settings.get(CraftCosts.BUY).equals(settings.get(RecipeBook.PRICE)))
                // A reverse recipe can make this ingredient by buying our own output.
                .filter(q -> q.parts().isEmpty() || !costs.rawMaterials(key, 1).containsKey(output))
                .map(CraftQuote::unitCost).orElse(-1.0);
    }

    Map<String, Object> describe(Recipe recipe, List<String> lore) {
        var fields = new HashMap<String, Object>();
        var out = recipe.outputs().getFirst();
        fields.put("item", out.key());
        fields.put("kind", recipe.kind().name().toLowerCase(Locale.ROOT));
        recipe.where().ifPresent(lore::add);
        if (recipe.coins() > 0) lore.add(Format.coins(recipe.coins()) + " coins");
        recipe.time().filter(t -> !t.isZero()).ifPresent(t -> {
            lore.add(t.toString().substring(2).toLowerCase(Locale.ROOT));
            // Cole's perk takes a quarter off a job that starts while he is in office.
            if (recipe.kind() == RecipeKind.FORGE && t.toMinutes() >= 60 && values.get(MOLTEN_FORGE).orElse(false)) {
                lore.add(Duration.ofMinutes(t.toMinutes() * 3 / 4).toString().substring(2).toLowerCase(Locale.ROOT)
                        + " if started now (Cole)");
            }
        });
        recipe.requirement().ifPresent(lore::add);
        if (recipe.kind() == RecipeKind.CRAFTING || recipe.kind() == RecipeKind.FORGE) {
            CraftNeeds.of(recipe, values.get(PlayerProgress.VALUE).orElse(PlayerProgress.NONE), OptionalLong.empty()).stream()
                    .filter(need -> !need.text().startsWith("Heart of")).forEach(need -> lore.add("Needs " + need.text()
                            + (need.state() == AccessoryNeed.State.MISSING && !need.progress().isEmpty() ? " · " + need.progress() : "")));
        }
        var parts = new LinkedHashMap<String, Long>();
        for (var input : recipe.inputs()) parts.merge(input.key(), input.count(), Long::sum);
        double cost = recipe.coins();
        for (var part : parts.entrySet()) {
            double unit = unit(part.getKey(), out.key());
            if (unit <= 0) {
                cost = -1;
                break;
            }
            cost += unit * part.getValue();
        }
        boolean npc = prices.valuation() == Valuation.NPC;
        // Who waits for buy orders also waits for the sale.
        var offer = npc || !settings.get(RecipeBook.PRICE).equals("order") ? OptionalDouble.empty() : RecipeBookProfit.offer(prices, out.key());
        double value = offer.orElse(prices.worthOf(out.key()).orElse(-1)) * out.count();
        if (npc) lore.add("NPC prices");
        if (cost >= 0) fields.put("cost", cost);
        if (value > 0) fields.put("value", value);
        if (cost > 0) lore.add("Cost " + Format.coins(cost));
        if (value > 0) lore.add("Sells for " + Format.coins(value));
        if (cost >= 0 && value > 0 && !parts.containsKey(out.key())) {
            double net = offer.isPresent() ? SaleFees.of(values).afterBazaar(value) : npc || prices.bazaarSell(out.key()).isEmpty() && prices.lowestBin(out.key()).isEmpty()
                    ? value : CraftCost.sale(prices, BazaarTax.points(values), AuctionFees.claimRate(values), out.key(), Math.toIntExact(out.count()));
            if (net > 0) {
                fields.put("profit", net - cost);
                if (net != cost) lore.add("Profit " + Format.coins(net - cost));
            }
        }
        if (settings.get(RecipeBook.CAN_MAKE)) {
            var stock = new HashMap<String, Long>();
            inventory.contains(item -> {
                stock.merge(prices.priceKey(item), (long) item.count(), Long::sum);
                return false; // Visit every inventory slot once.
            });
            values.get(SackStock.STOCK).ifPresent(sacks -> parts.keySet().forEach(key ->
                    sacks.forItem(key).or(() -> sacks.forName(ShoppingListBook.name(prices, key)))
                            .ifPresent(e -> stock.merge(key, e.amount(), Long::sum))));
            long missing = missing(parts, stock);
            boolean funded = recipe.coins() <= values.get(SkyblockValues.PURSE).orElse(0L);
            boolean allowed = allowed(recipe);
            fields.put("craftable", missing == 0 && funded && allowed);
            if (missing > 0) lore.add("Missing: " + missing + (missing == 1 ? " item" : " items"));
            if (!funded) lore.add("Not enough coins");
            if (missing == 0 && funded && allowed) lore.add("Can make now");
        }
        return Map.copyOf(fields);
    }

    private boolean allowed(Recipe recipe) {
        long tier = values.get(HOTM).orElse(Long.MAX_VALUE);
        return recipe.requirement().filter(need -> need.startsWith(NEEDS_HOTM))
                .map(need -> Long.parseLong(need.substring(NEEDS_HOTM.length()).replaceFirst("\\D.*", "")) <= tier).orElse(true);
    }

    RecipeBookOdds odds() {
        return new RecipeBookOdds(settings, values, trackers);
    }

    /** What a drop is worth per kill, with the player's Magic Find where that is known, negative if unknown. */
    double worth(ItemSources.Mob mob, ItemSources.Drop drop) {
        var chance = drop.perKill();
        double price = prices.worthOf(drop.key()).orElse(-1);
        return chance.isEmpty() || price < 0 ? -1 : chance.getAsDouble() * odds().factor(mob, drop) * drop.count() * price;
    }

    // Check the selected row's immediate ingredients only. A cheaper alternative must not count.
    long missing(Map<String, Long> parts, Map<String, Long> stock) {
        long missing = 0;
        for (var part : parts.entrySet()) {
            var plan = RecipePlan.plan(recipes, part.getKey(), part.getValue(), stock, k -> -1, 0);
            missing += plan.rawMissing().getOrDefault(part.getKey(), 0L);
        }
        return missing;
    }
}
