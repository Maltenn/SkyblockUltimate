package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.CraftUnlocks.Unlock;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.features.items.MinionTable.Minion;
import io.github.maltenn.skyblockultimate.features.items.MinionYield.Day;
import io.github.maltenn.skyblockultimate.features.items.MinionYield.Setup;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.ToDoubleFunction;
import java.util.stream.IntStream;

/**
 * The best tier, fuel and upgrades of every minion for one player: what each combination makes, sells for and costs. One
 * instance per price, setting and progress change.
 */
final class MinionPlans {
    /** From this share of what the Bazaar takes a day on, a full set lowers its own price. */
    static final double SLOW = 0.10;
    private static final List<String> FOREVER = List.of("ENCHANTED_LAVA_BUCKET", "MAGMA_BUCKET", "PLASMA_BUCKET");
    private static final double NOTHING = 1e-9;
    private static final double QUICK = 30;
    private static final int FEW = 4;

    /** A chest that stands beside a minion. */
    record Chest(String item, String name, int slots) {}

    /** Smallest first. */
    static final List<Chest> CHESTS = List.of(new Chest("SMALL_ENCHANTED_CHEST", "Small Storage", 3),
            new Chest("MEDIUM_ENCHANTED_CHEST", "Medium Storage", 9), new Chest("LARGE_ENCHANTED_CHEST", "Large Storage", 15),
            new Chest("XLARGE_ENCHANTED_CHEST", "X-Large Storage", 21), new Chest("XXLARGE_ENCHANTED_CHEST", "XX-Large Storage", 27));

    static Optional<Chest> chest(int slots) { return CHESTS.stream().filter(chest -> chest.slots == slots).findFirst(); }

    /**
     * @param hours between two visits
     * @param budget coins for one minion, infinite for no limit
     * @param fuel {@code auto}, {@code none} or an item id
     * @param upgrades {@code auto}, {@code none}, {@code compactor} or {@code compactor_diamonds}
     * @param patience days a coin may take to come back
     */
    record Wish(double hours, double budget, String fuel, String upgrades, double patience) {}

    /**
     * @param found the first tier is no craft and its price is not in {@code coins}
     * @param bought a finished one is the cheaper or the only way
     */
    record Price(double coins, boolean found, boolean bought, OptionalDouble craft, OptionalDouble buy) {}

    /**
     * @param coins a day after fees
     * @param price of the minion alone, null when nobody knows
     * @param extras coins for fuel, upgrades and a chest the player has to buy
     * @param within whether the budget pays for it
     */
    record Plan(Minion minion, Setup setup, Day day, double coins, Price price, double extras, AccessoryNeed need,
                boolean within) {
        OptionalDouble cost() { return price == null ? OptionalDouble.empty() : OptionalDouble.of(price.coins + extras); }

        /** Days until it has paid for itself. */
        OptionalDouble payback() {
            return price == null || price.found || coins <= NOTHING ? OptionalDouble.empty()
                    : OptionalDouble.of((price.coins + extras) / coins);
        }

        /** Its recipes have to be unlocked, and nobody sells a finished one. */
        boolean locked() { return need != null && need.state() == AccessoryNeed.State.MISSING && (price == null || !price.bought); }
    }

    /** What a full set of a minion brings to a market. {@code share} is of what the Bazaar takes of it a day. */
    record Market(String item, double share) {}

    /** The best tier over the player's patience, and the one for somebody who wants the coins back within weeks. */
    record Pair(Plan coins, Plan quick) {}

    final Wish wish;
    private final Prices prices;
    private final String source;
    private final SaleFees fees;
    private final MinionUpgrades costs;
    private final PlayerProgress progress;
    private final Map<String, Integer> owned;
    private final Map<String, Double> units = new HashMap<>();
    private final Map<String, OptionalDouble> extras = new HashMap<>();
    private final Map<String, Pair> plans = new HashMap<>();
    private final Map<String, List<Set<String>>> sets = new HashMap<>();
    final boolean npc;

    /**
     * @param costs every material at its price, nothing held
     * @param owned slots of the chests the player's own minions have, by the minion's name
     */
    MinionPlans(Prices prices, String source, SaleFees fees, MinionUpgrades costs, PlayerProgress progress, Map<String, Integer> owned,
                Wish wish) {
        this.prices = prices;
        this.source = source;
        this.fees = fees;
        this.costs = costs;
        this.progress = progress;
        this.owned = owned;
        this.wish = wish;
        npc = MinionCoins.npc(prices, source);
    }

    /** Every minion with known drops. */
    static List<Minion> minions() {
        return MinionTable.names().stream().filter(minion -> !MinionFacts.drops(minion.id()).isEmpty())
                .sorted(Comparator.comparing(Minion::name)).toList();
    }

    /** Fuel, not time, decides what this one brings, so {@code items.inferno_minion} counts it at its own menu. */
    static final String INFERNO = "INFERNO_GENERATOR";

    static Minion inferno() { return MinionTable.names().stream().filter(minion -> minion.id().equals(INFERNO)).findFirst().orElseThrow(); }

    /** Whether it is one of the player's choices: somebody who has not come that far reads nothing about it. */
    boolean infernoOpen() {
        var need = need(inferno(), progress);
        return owned.containsKey(inferno().name()) || need != null && need.state() == AccessoryNeed.State.MET;
    }

    /** The ones no usable source tells about. */
    static List<Minion> unknown() {
        return MinionTable.names().stream().filter(minion -> MinionFacts.unknown(minion.id()))
                .sorted(Comparator.comparing(Minion::name)).toList();
    }

    /** What one item brings after fees, 0 when nobody is known to buy it. */
    double unit(String item) {
        return units.computeIfAbsent(item, id -> MinionCoins.of(prices, source, id, fees).orElse(0));
    }

    private final ToDoubleFunction<String> unit = this::unit;

    /** What a fuel or an upgrade costs, bought or crafted. */
    OptionalDouble extra(String item) {
        return item.isEmpty() ? OptionalDouble.of(0) : extras.computeIfAbsent(item, id -> npc ? costs.crafted(id) : costs.cost(id, 1));
    }

    /** What a finished one usually costs, empty where nobody sells it. */
    private OptionalDouble buy(Minion minion, int tier) {
        return npc ? OptionalDouble.empty() : CraftCost.typical(prices, minion.key(tier));
    }

    /** @param locked its recipes are not open yet, so only a finished one helps */
    Price price(Minion minion, int tier, boolean locked) {
        var craft = costs.total(minion, tier);
        var made = craft.map(total -> OptionalDouble.of(total.coins())).orElseGet(OptionalDouble::empty);
        boolean found = craft.filter(MinionUpgrades.Total::found).isPresent();
        var buy = buy(minion, tier);
        if (buy.isPresent() && (made.isEmpty() || found || locked || buy.getAsDouble() < made.getAsDouble())) {
            return new Price(buy.getAsDouble(), false, true, made, buy);
        }
        return made.isEmpty() ? null : new Price(made.getAsDouble(), found, false, made, buy);
    }

    static AccessoryNeed need(Minion minion, PlayerProgress progress) {
        var unlock = MinionFacts.unlock(minion.id()).orElse(null);
        if (unlock == null) return null;
        if (!unlock.slayer()) {
            return AccessoryNeed.collection(new Unlock(unlock.name(), unlock.category(), unlock.tier(), unlock.amount()), progress);
        }
        return AccessoryNeed.use(new io.github.maltenn.skyblockultimate.api.item.ItemNeed("SLAYER", unlock.name(), unlock.tier()),
                progress, java.util.OptionalLong.empty());
    }

    Pair best(Minion minion) { return plans.computeIfAbsent(minion.id(), id -> search(minion)); }

    private Pair search(Minion minion) {
        var need = need(minion, progress);
        boolean locked = need != null && need.state() == AccessoryNeed.State.MISSING;
        boolean sold = locked && IntStream.rangeClosed(1, minion.tiers()).anyMatch(tier -> buy(minion, tier).isPresent());
        Plan coins = null;
        Plan quick = null;
        for (int tier = 1; tier <= minion.tiers(); tier++) {
            var price = price(minion, tier, locked);
            // Locked, but somebody sells finished ones of other tiers.
            if (sold && (price == null || !price.bought)) continue;
            for (int chest : chests(minion)) {
                var plans = setups(minion, tier, chest, price, need);
                boolean full = false;
                var most = leader(plans, wish.patience);
                var soon = leader(plans, QUICK);
                if (most != null) {
                    if (coins == null || BY_VALUE.compare(score(most, wish.patience), score(coins, wish.patience)) > 0) coins = most;
                    if (quick == null || BY_VALUE.compare(score(soon, QUICK), score(quick, QUICK)) > 0) quick = soon;
                    full = most.day.fullAfter() < wish.hours || soon.day.fullAfter() < wish.hours;
                }
                // More room brings nothing to one that never fills up.
                if (!full) break;
            }
        }
        return new Pair(coins, quick);
    }

    private Plan leader(List<Plan> plans, double days) {
        return plans.stream().max(Comparator.comparing((Plan plan) -> score(plan, days), BY_VALUE)).orElse(null);
    }

    /** Every setup worth a look with one size of chest. */
    private List<Plan> setups(Minion minion, int tier, int chest, Price price, AccessoryNeed need) {
        var plans = new ArrayList<Plan>();
        for (var upgrades : sets(minion)) {
            var plan = plan(minion, new Setup(tier, "", upgrades, chest), price, need);
            if (plan != null) plans.add(plan);
        }
        // Fuel makes everything faster alike, so only the best few without it are tried with every fuel.
        plans.sort(Comparator.comparing((Plan plan) -> score(plan, wish.patience), BY_VALUE).reversed());
        var few = List.copyOf(plans.subList(0, Math.min(FEW, plans.size())));
        if (!wish.fuel.equals("auto") && !wish.fuel.equals("none")) plans.clear();
        for (var plain : few) {
            for (String fuel : fuels()) {
                if (fuel.isEmpty()) continue;
                var plan = plan(minion, plain.setup.withFuel(fuel), price, need);
                if (plan != null) plans.add(plan);
            }
        }
        return plans;
    }

    /** Slots of the chest its minions have, 0 for none or unknown. */
    int owned(Minion minion) { return owned.getOrDefault(minion.name(), 0); }

    /** The chest the player would have to buy for a setup. */
    Optional<Chest> bought(Minion minion, Setup setup) {
        return setup.chest() == owned(minion) ? Optional.empty() : chest(setup.chest());
    }

    /** What stands there now, then each bigger one with a price while the player leaves the upgrades to us. */
    private List<Integer> chests(Minion minion) {
        var slots = new ArrayList<Integer>(List.of(owned(minion)));
        if (!wish.upgrades.equals("auto")) return slots;
        for (var chest : CHESTS) if (chest.slots > slots.getFirst() && extra(chest.item).isPresent()) slots.add(chest.slots);
        return slots;
    }

    /** @return null when the price of its fuel or an upgrade is missing that the player has not chosen */
    private Plan plan(Minion minion, Setup setup, Price price, AccessoryNeed need) {
        double extra = 0;
        for (String item : items(setup)) {
            var cost = extra(item);
            if (cost.isEmpty()) {
                boolean chosen = !(item.equals(setup.fuel()) ? wish.fuel : wish.upgrades).equals("auto");
                if (!chosen) return null;
                price = null;
            }
            extra += cost.orElse(0);
        }
        var chest = bought(minion, setup);
        if (chest.isPresent()) extra += extra(chest.get().item).orElse(0);
        var day = MinionYield.day(minion, setup, wish.hours);
        return new Plan(minion, setup, day, day.coins(unit), price, extra, need,
                price != null && price.coins + extra <= wish.budget);
    }

    private static List<String> items(Setup setup) {
        var items = new ArrayList<>(setup.upgrades());
        if (!setup.fuel().isEmpty()) items.add(setup.fuel());
        return items;
    }

    /** Payable first, then by worth: income over the player's patience less its price, or the cheapest beyond the budget. */
    private record Score(int group, double worth) {}

    private static final Comparator<Score> BY_VALUE = Comparator.comparingInt(Score::group).thenComparingDouble(Score::worth);

    private Score score(Plan plan, double days) {
        if (plan.price == null) return new Score(0, plan.coins);
        double cost = plan.price.coins + plan.extras;
        return plan.within ? new Score(2, plan.coins * days - cost) : new Score(1, -cost);
    }

    private List<String> fuels() {
        return switch (wish.fuel) {
            case "none" -> List.of("");
            case "auto" -> {
                var fuels = new ArrayList<String>(List.of(""));
                for (String fuel : FOREVER) if (extra(fuel).isPresent()) fuels.add(fuel);
                yield fuels;
            }
            default -> List.of(wish.fuel);
        };
    }

    private List<Set<String>> sets(Minion minion) {
        return sets.computeIfAbsent(minion.id(), id -> switch (wish.upgrades) {
            case "none" -> List.of(Set.of());
            case "compactor" -> List.of(Set.of(compactor(minion)));
            case "compactor_diamonds" -> List.of(Set.of(compactor(minion), MinionYield.DIAMONDS));
            default -> pairs(minion);
        });
    }

    /** What compacts its drops: raw ore needs the Dwarven one. */
    static String compactor(Minion minion) {
        return MinionFacts.tool(minion.id()).filter(tool -> tool.upgrade().equals(MinionYield.SMELTER)).isPresent()
                ? MinionYield.DWARVEN : MinionYield.COMPACTOR;
    }

    static List<String> upgrades(Minion minion) {
        var all = new ArrayList<String>(List.of(compactor(minion)));
        MinionFacts.tool(minion.id()).ifPresent(tool -> all.add(tool.upgrade()));
        MinionFacts.adds(minion.id()).ifPresent(more -> all.add(more.upgrade()));
        all.add(MinionYield.DIAMONDS);
        if (MinionFacts.soil(minion.id())) all.add(MinionYield.SOIL);
        all.add(MinionYield.FLYCATCHER);
        all.add(MinionYield.EXPANDER);
        return all;
    }

    private static List<Set<String>> pairs(Minion minion) {
        var all = upgrades(minion);
        var pairs = new ArrayList<Set<String>>(List.of(Set.of()));
        for (int i = 0; i < all.size(); i++) {
            pairs.add(Set.of(all.get(i)));
            for (int j = i + 1; j < all.size(); j++) {
                // The Dwarven one smelts by itself.
                if (all.get(i).equals(MinionYield.DWARVEN) && all.get(j).equals(MinionYield.SMELTER)) continue;
                pairs.add(Set.of(all.get(i), all.get(j)));
            }
        }
        return pairs;
    }

    /** Coins a day of another setup of the same minion. */
    double coins(Minion minion, Setup setup, double hours) { return MinionYield.day(minion, setup, hours).coins(unit); }

    /**
     * What an upgrade adds a day to this tier and fuel: the best two with it against the best two without. Negative when
     * something else is always better in its slot.
     */
    double gain(Plan plan, String upgrade) {
        double with = Double.NEGATIVE_INFINITY;
        double without = Double.NEGATIVE_INFINITY;
        for (var set : pairs(plan.minion)) {
            double coins = coins(plan.minion, plan.setup.withUpgrades(set), wish.hours);
            if (set.contains(upgrade)) with = Math.max(with, coins);
            else without = Math.max(without, coins);
        }
        return with - without;
    }

    /** What a fuel adds a day before its own price. */
    double fuelGain(Plan plan, String fuel) {
        return coins(plan.minion, plan.setup.withFuel(fuel), wish.hours) - coins(plan.minion, plan.setup.withFuel(""), wish.hours);
    }

    /** What a hopper pays a day for everything, with nobody ever emptying the minion. */
    double hopper(Plan plan, double percent) {
        return plan.day.unlimited(plan.setup.compacts(), item -> prices.npcSell(item).orElse(0)) * percent / 100;
    }

    /** Skill XP a day by skill, before any boost. */
    static Map<String, Double> xp(Day day) {
        var xp = new HashMap<String, Double>();
        day.items().forEach((item, count) -> {
            var own = MinionXpTable.find(item);
            var rate = own.isPresent() ? own : MinionXpTable.find(MinionFacts.raw(item));
            rate.ifPresent(r -> {
                double each = r.xpPerItem() * (own.isPresent() ? 1 : MinionFacts.units(item));
                if (each > 0) xp.merge(r.skill(), each * count, Double::sum);
            });
        });
        return xp;
    }

    /** The item that brings most of its coins, in every form of it, against what the Bazaar takes of them a day. */
    Optional<Market> market(Plan plan, long minions) {
        if (npc || plan.coins <= NOTHING) return Optional.empty();
        var worth = new HashMap<String, Double>();
        var raw = new HashMap<String, Double>();
        plan.day.items().forEach((item, count) -> {
            worth.merge(MinionFacts.raw(item), count * unit(item), Double::sum);
            raw.merge(MinionFacts.raw(item), count * MinionFacts.units(item), Double::sum);
        });
        String most = worth.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
        double taken = 0;
        String busiest = most;
        double best = 0;
        for (String item = most; item != null; item = MinionFacts.up(item).map(MinionFacts.Form::item).orElse(null)) {
            var book = prices.bazaarBook(item).orElse(null);
            if (book == null) continue;
            // Instant sales end in buy orders; an offer waits for people who buy at once.
            double volume = (source.equals("bazaar_buy") ? book.instantBuysWeek() : book.instantSellsWeek()) / 7.0 * MinionFacts.units(item);
            taken += volume;
            if (volume > best) {
                best = volume;
                busiest = item;
            }
        }
        if (taken <= 0 || prices.npcSell(most).orElse(0) >= unit(most)) return Optional.empty();
        return Optional.of(new Market(busiest, raw.get(most) * minions / taken));
    }

    /** Everything to buy for a minion up to a tier, the dearest first. */
    List<Map.Entry<String, Long>> materials(Minion minion, int tier) {
        var all = new HashMap<String, Long>();
        for (int i = 1; i <= tier; i++) {
            costs.upgrade(minion.name(), i).ifPresent(step -> step.buy().forEach((id, count) -> all.merge(id, count, Long::sum)));
        }
        return sorted(all.entrySet());
    }

    private List<Map.Entry<String, Long>> sorted(Collection<Map.Entry<String, Long>> parts) {
        var known = new HashSet<Map.Entry<String, Long>>(parts);
        return known.stream().sorted(Comparator.comparingDouble((Map.Entry<String, Long> part) ->
                -costs.cost(part.getKey(), part.getValue()).orElse(0)).thenComparing(Map.Entry::getKey)).toList();
    }

    OptionalDouble cost(String item, long count) { return costs.cost(item, count); }
}
