package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.DropOdds;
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
    private static final int GUESS = 5, MOBS = 6, WEEK = 7, SHORT = 40;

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
     * @param killed how many of a mob the player ever killed
     */
    record Player(boolean stranded, OptionalDouble purse, Function<String, OptionalLong> balance, CraftedMinions crafted,
                  double hours, boolean compactor, PlayerProgress progress, ToDoubleFunction<String> rate,
                  ToDoubleBiFunction<Mob, Drop> luck, ToDoubleFunction<String> pace,
                  ToDoubleFunction<String> killed) {}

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
                    rate > 0 ? units / rate : Double.NaN, 0, true, true,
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
            ways.add(new MaterialWay(Kind.SHOP, name.isEmpty() ? "Shop" : name, how, island, place, key, hours, 0, open,
                    recipe.coins() <= 0 || units <= WEEK * STOCK, List.copyOf(facts)));
        }
    }

    /** Items for one kill by the number of the mob, in every form the list can use. NaN at a chance nobody knows. */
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
        // Tables list one mob once for each of its levels.
        var best = new LinkedHashMap<String, Map.Entry<Mob, Double>>();
        drops(key, crafted).forEach((index, yield) -> {
            var mob = sources.mobs.get(index);
            String island = MaterialWay.byName(mob.place());
            // On Stranded a place we have no id for is some island all the same.
            if (!reached(island) || player.stranded && island.isEmpty() && !mob.fished()) return;
            best.merge(mob.name() + "/" + mob.place(), Map.entry(mob, Double.isNaN(yield) ? 0 : yield), (a, b) -> a.getValue() >= b.getValue() ? a : b);
        });
        // What the player already kills comes first: the best chance often belongs to a boss few can beat.
        best.values().stream().sorted(Comparator.comparingDouble((Map.Entry<Mob, Double> e) -> -player.killed.applyAsDouble(e.getKey().name()))
                .thenComparing(e -> -e.getValue())).limit(MOBS).forEach(e -> {
                    var mob = e.getKey();
                    boolean known = e.getValue() > 0;
                    double kills = known ? Math.ceil(units / e.getValue()) : 0;
                    double pace = known ? player.pace.applyAsDouble(mob.name()) : 0;
                    var facts = new ArrayList<String>(needs(mob));
                    String level = DropOdds.needs(mob.name(), player.progress);
                    if (!level.isEmpty()) facts.add(level);
                    if (pace > 0) facts.add("At your " + Format.shortNumber(pace) + " an hour");
                    ways.add(new MaterialWay(Kind.MOB, mob.name(), known ? (e.getValue() < 1 ? "About " : "") + times(mob, (long) kills) : "Chance not known",
                            MaterialWay.byName(mob.place()), "", key, pace > 0 ? kills / pace : Double.NaN, e.getValue(),
                            !DropOdds.locked(mob.name(), player.progress), false, List.copyOf(facts)));
                });
    }

    /** What it takes, in short. Sentences of the tables come in pieces: one that is whole again and not long stays. */
    private static List<String> needs(Mob mob) {
        if (mob.needs().stream().anyMatch(need -> need.endsWith("."))) {
            String whole = String.join(" ", mob.needs());
            return whole.length() <= 60 ? List.of(whole) : List.of();
        }
        return mob.needs().stream().filter(need -> !need.startsWith("Fished") && need.length() <= SHORT).toList();
    }

    /** {@code 1,234 kills}, or what else is done with it. */
    private static String times(Mob mob, long count) {
        String word = mob.fished() ? "catch" : mob.name().endsWith(" Corpse") ? "corpse" : mob.name().endsWith(" Gift") ? "gift" : "kill";
        return ShoppingListCard.count(count) + " " + word + (count == 1 ? "" : word.equals("catch") ? "es" : "s");
    }

    /** Villagers live only on Stranded islands. */
    private void trades(List<MaterialWay> ways, String key, long units) {
        for (var trade : sources.trades(key)) {
            long cost = Math.ceilDiv(units, trade.result().count()) * trade.cost().count();
            ways.add(new MaterialWay(Kind.TRADE, "Villager", ShoppingListCard.count(cost) + " "
                    + ShoppingListBook.name(prices, trade.cost().key()), MaterialWay.HOME, "", key, Double.NaN, 0, true, true, List.of()));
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

    private static double perDay(MinionYield.Day day, String raw) {
        return day.items().entrySet().stream().filter(item -> MinionFacts.raw(item.getKey()).equals(raw))
                .mapToDouble(item -> item.getValue() * MinionFacts.units(item.getKey())).sum();
    }

    private MaterialWay minion(Minion minion, String raw, double needed, Set<String> crafted) {
        var tier = tier(minion);
        // Compacted items are of no use where the list needs the plain ones.
        boolean compacted = MinionFacts.up(raw).filter(form -> crafted.contains(form.item())).isPresent();
        boolean compact = player.compactor && compacted;
        var tool = MinionFacts.tool(minion.id()).filter(t -> t.into().equals(raw));
        var upgrades = new java.util.HashSet<String>();
        if (compact) upgrades.add(MinionPlans.compactor(minion));
        if (tool.isPresent() && !upgrades.contains(MinionYield.DWARVEN)) upgrades.add(tool.get().upgrade());
        var setup = new Setup(tier.tier(), "", upgrades, 0);
        var day = MinionYield.day(minion, setup, player.hours);
        double perDay = perDay(day, raw);
        if (perDay <= 0) return null;
        var need = MinionPlans.need(minion, player.progress);
        boolean open = need == null || need.state() != AccessoryNeed.State.MISSING;
        var facts = new ArrayList<String>();
        if (need != null && need.state() != AccessoryNeed.State.MET) {
            facts.add((open ? "Check " : "Needs ") + need.text() + (open || need.progress().isEmpty() ? "" : " · " + need.progress()));
        }
        facts.add(tier.why());
        facts.add(Format.shortNumber(perDay) + " a day from one, emptied every " + MinionDetails.every(player.hours)
                + (upgrades.isEmpty() ? ", no fuel or upgrades" : ", with " + MinionDetails.extras(setup)));
        if (day.fullAfter() < player.hours) facts.add("Full after " + MinionDetails.hours(day.fullAfter()));
        if (compacted && !compact) {
            double more = perDay(MinionYield.day(minion, setup.withUpgrades(Set.of(MinionPlans.compactor(minion))), player.hours), raw);
            if (more > perDay) facts.add("With a " + (tool.isPresent() ? "Dwarven" : "Super") + " Compactor: " + MinionDetails.hours(24 * needed / more));
        }
        return new MaterialWay(Kind.MINION, minion.name() + " " + Format.roman(tier.tier()), "One minion", MaterialWay.HOME, "",
                minion.key(tier.tier()), 24 * needed / perDay, 0, open, false, List.copyOf(facts));
    }
}
