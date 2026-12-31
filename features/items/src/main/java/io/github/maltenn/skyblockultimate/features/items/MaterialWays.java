package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.features.items.ItemSources.Drop;
import io.github.maltenn.skyblockultimate.features.items.ItemSources.Mob;
import io.github.maltenn.skyblockultimate.features.items.MaterialWay.Kind;
import io.github.maltenn.skyblockultimate.features.items.MinionTable.Minion;
import io.github.maltenn.skyblockultimate.features.items.MinionYield.Setup;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToDoubleBiFunction;
import java.util.function.ToDoubleFunction;

/** Every way we know to get one material, and how long the ones take that can be worked out. */
final class MaterialWays {
    /** A day, of one item at one NPC: hypixel-skyblock.fandom.com, End Stone, revision 497783. */
    static final long STOCK = 640;
    /** From this part of the purse on, coins are no longer the easy way. */
    private static final double SMALL = 0.1;
    private static final int GUESS = 5, MOBS = 5;

    /**
     * What we know about the player.
     *
     * @param stranded only the own island and the Garden can be reached
     * @param purse empty when not seen
     * @param balance of a shop currency
     * @param hours between two visits to the minions
     * @param compactor whether a Super Compactor can be made
     * @param rate items an hour by a counter of {@link GatherPlaces}, 0 when unknown
     * @param luck how much more a mob drops than the table says
     * @param pace kills an hour, 0 when unknown
     */
    record Player(boolean stranded, OptionalDouble purse, Function<String, OptionalLong> balance, CraftedMinions crafted,
                  double hours, boolean compactor, PlayerProgress progress, ToDoubleFunction<String> rate,
                  ToDoubleBiFunction<Mob, Drop> luck, ToDoubleFunction<String> pace) {}

    private static Map<String, List<Minion>> minions;

    private final Recipes recipes;
    private final Prices prices;
    private final ItemSources sources;
    private final Player player;

    MaterialWays(Recipes recipes, Prices prices, ItemSources sources, Player player) {
        this.recipes = recipes;
        this.prices = prices;
        this.sources = sources;
        this.player = player;
    }

    /**
     * @param units how many are missing
     * @param crafted what the list makes on the way: a drop of Enchanted Coal only helps where that is needed
     */
    List<MaterialWay> of(String key, long units, Set<String> crafted) {
        var ways = new ArrayList<MaterialWay>();
        gather(ways, key, units);
        shops(ways, key, units);
        mobs(ways, key, units, crafted);
        if (player.stranded) trades(ways, key, units);
        minion(key, units, crafted, ways);
        return List.copyOf(ways);
    }

    private boolean reached(String island) {
        return !player.stranded || island.isEmpty() || island.equals(MaterialWay.HOME) || island.equals(MaterialWay.GARDEN);
    }

    private void gather(List<MaterialWay> ways, String key, long units) {
        for (var place : GatherPlaces.of(key)) {
            if (!reached(place.island())) continue;
            double rate = place.rate().isEmpty() ? 0 : player.rate.applyAsDouble(place.rate());
            ways.add(new MaterialWay(Kind.GATHER, place.where(), place.how(), place.island(), place.place(), key,
                    rate > 0 ? units / rate : Double.NaN, 0, true,
                    rate > 0 ? List.of("At your " + Format.shortNumber(rate) + " an hour") : List.of()));
        }
    }

    private void shops(List<MaterialWay> ways, String key, long units) {
        for (var recipe : recipes.producing(key)) {
            if (recipe.kind() != RecipeKind.NPC_SHOP || recipe.inputs().size() > 1 || recipe.outputs().size() > 1) continue;
            if (recipe.inputs().isEmpty() == recipe.coins() <= 0) continue;
            long amount = recipe.outputs().getFirst().count();
            String where = recipe.where().orElse("");
            var npc = sources.npc(where);
            String name = where.replaceFirst(" \\((?:Rift )?NPC\\)$", "");
            String island = player.stranded ? MaterialWay.HOME : npc.map(n -> Islands.id(n.island())).orElse("");
            var facts = new ArrayList<String>();
            boolean open;
            double hours = Double.NaN;
            String how;
            if (recipe.inputs().isEmpty()) {
                double coins = Math.ceilDiv(units, amount) * recipe.coins();
                open = player.purse.isEmpty() || player.purse.getAsDouble() >= coins;
                how = Format.coins(coins) + " coins";
                if (!open) facts.add("Your purse has " + Format.coins(player.purse.getAsDouble()));
                // Only next to nothing can be set against time.
                if (player.purse.isPresent() && coins <= SMALL * player.purse.getAsDouble()) hours = 24 * (Math.ceilDiv(units, STOCK) - 1);
                if (units > STOCK) facts.add("An NPC sells about " + STOCK + " of an item a day");
            } else {
                var cost = recipe.inputs().getFirst();
                String currency = ShopOffer.NAMES.getOrDefault(cost.key(), cost.key().startsWith("SKYBLOCK_") ? ""
                        : ShoppingListBook.name(prices, cost.key()));
                if (currency.isEmpty()) continue;
                long sum = new ShopOffer(cost.key(), currency, cost.count(), amount, name).cost(units);
                var have = player.balance.apply(cost.key());
                open = have.isEmpty() || have.getAsLong() >= sum;
                how = ShoppingListCard.count(sum) + " " + currency;
                if (!open) facts.add("You have " + ShoppingListCard.count(have.getAsLong()));
            }
            if (player.stranded) facts.add("Only if this NPC lives on your island");
            String place = !player.stranded && npc.isPresent() && MuseumPanel.leads(name) ? name : "";
            ways.add(new MaterialWay(Kind.SHOP, name.isEmpty() ? "Shop" : name, how, island, place, key, hours, 0, open, List.copyOf(facts)));
        }
    }

    /** Items for one kill, in every form the list can use. NaN when a mob drops it at a chance nobody knows. */
    private Map<Integer, Double> drops(String key, Set<String> crafted) {
        var mobs = new LinkedHashMap<Integer, Double>();
        double units = 1;
        for (String form = key; form != null;) {
            double each = units;
            for (var from : sources.drops(form)) {
                var mob = sources.mobs.get(from.mob());
                var chance = from.drop().perKill();
                double yield = chance.isEmpty() ? Double.NaN
                        : each * from.drop().count() * chance.getAsDouble() * player.luck.applyAsDouble(mob, from.drop());
                mobs.merge(from.mob(), yield, (a, b) -> Double.isNaN(a) ? b : Double.isNaN(b) ? a : (Double) (a + b));
            }
            var up = MinionFacts.up(form).filter(next -> crafted.contains(next.item()));
            units *= up.map(MinionFacts.Form::count).orElse(1L);
            form = up.map(MinionFacts.Form::item).orElse(null);
        }
        return mobs;
    }

    private void mobs(List<MaterialWay> ways, String key, long units, Set<String> crafted) {
        drops(key, crafted).entrySet().stream()
                .sorted(Comparator.comparingDouble((Map.Entry<Integer, Double> e) -> Double.isNaN(e.getValue()) ? 0 : -e.getValue()))
                .map(entry -> {
                    var mob = sources.mobs.get(entry.getKey());
                    return new Object() { final Mob found = mob; final double yield = entry.getValue(); };
                })
                .filter(e -> reached(MaterialWay.byName(e.found.place()))
                        // On Stranded a place we have no id for is some island all the same.
                        && (!player.stranded || !MaterialWay.byName(e.found.place()).isEmpty() || e.found.fished()))
                .limit(MOBS).forEach(e -> {
                    double kills = Math.ceil(units / e.yield);
                    double pace = player.pace.applyAsDouble(e.found.name());
                    boolean known = !Double.isNaN(e.yield) && e.yield > 0;
                    String word = e.found.fished() ? "catch" : "kill";
                    var facts = new ArrayList<String>(e.found.needs().stream().filter(need -> !need.startsWith("Fished")).toList());
                    if (known && pace > 0) facts.add("At your " + Format.shortNumber(pace) + " an hour");
                    ways.add(new MaterialWay(Kind.MOB, e.found.name(), !known ? "Chance not known" : (e.yield < 1 ? "About " : "")
                            + ShoppingListCard.count((long) kills) + " " + (kills == 1 ? word : word + (word.equals("kill") ? "s" : "es")),
                            MaterialWay.byName(e.found.place()), "", key, known && pace > 0 ? kills / pace : Double.NaN,
                            known ? e.yield : 0, true, List.copyOf(facts)));
                });
    }

    /** Villagers live only on Stranded islands. */
    private void trades(List<MaterialWay> ways, String key, long units) {
        for (var trade : sources.trades(key)) {
            long cost = Math.ceilDiv(units, trade.result().count()) * trade.cost().count();
            ways.add(new MaterialWay(Kind.TRADE, "Villager", ShoppingListCard.count(cost) + " "
                    + ShoppingListBook.name(prices, trade.cost().key()), MaterialWay.HOME, "", key, Double.NaN, 0, true, List.of()));
        }
    }

    private static List<Minion> makers(String raw) {
        if (minions == null) {
            var all = new HashMap<String, List<Minion>>();
            for (var minion : MinionPlans.minions()) {
                for (var drop : MinionFacts.drops(minion.id())) all.computeIfAbsent(drop.item(), id -> new ArrayList<>()).add(minion);
                MinionFacts.tool(minion.id()).ifPresent(tool -> all.computeIfAbsent(tool.into(), id -> new ArrayList<>()).add(minion));
            }
            minions = all;
        }
        return minions.getOrDefault(raw, List.of());
    }

    /** The tier the player would most likely place, and why. */
    private record Tier(int tier, String why) {}

    private Tier tier(Minion minion) {
        var icons = player.crafted.icons().values();
        int own = icons.stream().filter(icon -> icon.name().equals(minion.name())).mapToInt(CraftedMinions.Icon::highest).max().orElse(0);
        if (own > 0) return new Tier(Math.min(own, minion.tiers()), "The highest tier you crafted");
        var made = icons.stream().mapToInt(CraftedMinions.Icon::highest).filter(tier -> tier > 0).sorted().toArray();
        if (made.length > 0) return new Tier(Math.min(made[made.length / 2], minion.tiers()), "The usual tier of your minions");
        return new Tier(Math.min(GUESS, minion.tiers()), "Tier " + Format.roman(GUESS) + " assumed: open /craftedminions once");
    }

    /** The quickest minion for it, one that is unlocked before one that is not. */
    private void minion(String key, long units, Set<String> crafted, List<MaterialWay> ways) {
        String raw = MinionFacts.raw(key);
        double needed = units * MinionFacts.units(key);
        makers(raw).stream().map(minion -> minion(minion, raw, needed, crafted)).filter(way -> way != null)
                .min(Comparator.comparing((MaterialWay way) -> !way.open()).thenComparingDouble(MaterialWay::hours)).ifPresent(ways::add);
    }

    private MaterialWay minion(Minion minion, String raw, double needed, Set<String> crafted) {
        var tier = tier(minion);
        // Compacted items are of no use where the list needs the plain ones.
        boolean compact = player.compactor && MinionFacts.up(raw).filter(form -> crafted.contains(form.item())).isPresent();
        var tool = MinionFacts.tool(minion.id()).filter(t -> t.into().equals(raw));
        var upgrades = new java.util.HashSet<String>();
        if (compact) upgrades.add(MinionPlans.compactor(minion));
        if (tool.isPresent() && !upgrades.contains(MinionYield.DWARVEN)) upgrades.add(tool.get().upgrade());
        var setup = new Setup(tier.tier(), "", upgrades, 0);
        var day = MinionYield.day(minion, setup, player.hours);
        double perDay = 0;
        for (var item : day.items().entrySet()) {
            if (MinionFacts.raw(item.getKey()).equals(raw)) perDay += item.getValue() * MinionFacts.units(item.getKey());
        }
        if (perDay <= 0) return null;
        var need = MinionPlans.need(minion, player.progress);
        boolean open = need == null || need.state() != AccessoryNeed.State.MISSING;
        var facts = new ArrayList<String>();
        if (need != null && need.state() != AccessoryNeed.State.MET) {
            facts.add((open ? "Check " : "Needs ") + need.text() + (open || need.progress().isEmpty() ? "" : " · " + need.progress()));
        }
        facts.add(tier.why());
        facts.add(Format.shortNumber(perDay) + " a day, emptied every " + MinionDetails.every(player.hours)
                + (upgrades.isEmpty() ? ", no fuel or upgrades" : ", with " + MinionDetails.extras(setup)));
        if (day.fullAfter() < player.hours) facts.add("Full after " + MinionDetails.hours(day.fullAfter()));
        return new MaterialWay(Kind.MINION, minion.name() + " " + Format.roman(tier.tier()), "One minion", MaterialWay.HOME, "",
                minion.key(tier.tier()), 24 * needed / perDay, 0, open, List.copyOf(facts));
    }
}
