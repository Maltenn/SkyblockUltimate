package io.github.maltenn.skyblockultimate.features.items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.ToDoubleFunction;

/**
 * What a minion makes in a day and how much of it is still there when somebody empties it. A harvest takes two actions,
 * speed boosts add up, and everything counts as with nobody on the island. A kind of item stops when its stack is full
 * and no slot is left; a compactor needs room for the 159 items before each step.
 */
final class MinionYield {
    static final String COMPACTOR = "SUPER_COMPACTOR_3000", DWARVEN = "DWARVEN_COMPACTOR", DIAMONDS = "DIAMOND_SPREADING",
            SOIL = "CORRUPT_SOIL", FLYCATCHER = "FLYCATCHER_UPGRADE", EXPANDER = "MINION_EXPANDER", SMELTER = "AUTO_SMELTER",
            LAVA = "ENCHANTED_LAVA_BUCKET";
    static final int STACK = 64;
    /** One for ten items: hypixel-skyblock.fandom.com, Diamond Spreading. */
    private static final double DIAMOND_CHANCE = 0.1;
    /** One each from a corrupted mob: hypixel-skyblock.fandom.com, Corrupt Soil and Corrupted Mobs. */
    private static final String SULPHUR = "SULPHUR_ORE", FRAGMENT = "CORRUPTED_FRAGMENT";

    /**
     * @param fuel its id, empty for none
     * @param upgrades at most two
     * @param chest slots of a storage chest beside it
     */
    record Setup(int tier, String fuel, Set<String> upgrades, int chest) {
        Setup {
            upgrades = Set.copyOf(upgrades);
        }

        Setup(int tier) { this(tier, "", Set.of(), 0); }
        Setup withFuel(String next) { return new Setup(tier, next, upgrades, chest); }
        Setup withUpgrades(Set<String> next) { return new Setup(tier, fuel, next, chest); }
        Setup withChest(int slots) { return new Setup(tier, fuel, upgrades, slots); }
        boolean compacts() { return upgrades.contains(COMPACTOR) || upgrades.contains(DWARVEN); }
    }

    /**
     * @param items a day as they lie in the storage, compacted or not
     * @param made raw items a day without a storage limit
     * @param harvests a day
     * @param fullAfter hours until the main item stops, infinite while it lasts
     */
    record Day(Map<String, Double> items, Map<String, Double> made, double harvests, double fullAfter) {
        double coins(ToDoubleFunction<String> price) { return worth(items, price); }

        /** What everything made would bring, compacted as far as a day goes, with somebody emptying it in time. */
        double unlimited(boolean compacted, ToDoubleFunction<String> price) {
            double coins = 0;
            for (var entry : made.entrySet()) {
                double best = price.applyAsDouble(entry.getKey());
                double units = 1;
                if (compacted) {
                    for (var up = MinionFacts.up(entry.getKey()); up.isPresent(); up = MinionFacts.up(up.get().item())) {
                        units *= up.get().count();
                        if (units > entry.getValue()) break;
                        best = price.applyAsDouble(up.get().item()) / units;
                    }
                }
                coins += best * entry.getValue();
            }
            return coins;
        }
    }

    /** The forms of an item from raw to the last a compactor makes, the same for every minion. */
    private record Forms(String[] ids, long[] counts) {
        private static final Map<String, Forms> COMPACTED = new HashMap<>(), RAW = new HashMap<>();

        static Forms of(String raw, boolean compact) {
            return compact ? COMPACTED.computeIfAbsent(raw, Forms::compacted)
                    : RAW.computeIfAbsent(raw, id -> new Forms(new String[] {id}, new long[0]));
        }

        private static Forms compacted(String raw) {
            var names = new ArrayList<String>(List.of(raw));
            var steps = new ArrayList<Long>();
            for (var up = MinionFacts.up(raw); up.isPresent(); up = MinionFacts.up(up.get().item())) {
                names.add(up.get().item());
                steps.add(up.get().count());
            }
            return new Forms(names.toArray(String[]::new), steps.stream().mapToLong(Long::longValue).toArray());
        }
    }

    /** One kind of item that comes in, and the slots it has. */
    private static final class Chain {
        final String[] ids;
        final long[] counts;
        final double rate;
        int slots;
        long room;

        Chain(String raw, boolean compact, double rate) {
            var forms = Forms.of(raw, compact);
            ids = forms.ids;
            counts = forms.counts;
            this.rate = rate;
        }

        void slot() { room = room(counts, ++slots); }
        double fullAt() { return room / rate; }

        void put(double raw, double times, Map<String, Double> items) {
            // The last part of an item is not there yet, but the next days bring it: only what is compacted is whole.
            double left = raw;
            double unit = 1;
            for (long count : counts) unit *= count;
            for (int level = counts.length; level >= 0; level--) {
                double here = level == 0 ? left : Math.floor(left / unit + 1e-9);
                left = Math.max(0, left - here * unit);
                if (here > 0) items.merge(ids[level], here * times, Double::sum);
                if (level > 0) unit /= counts[level - 1];
            }
        }
    }

    private MinionYield() {}

    private static double worth(Map<String, Double> items, ToDoubleFunction<String> price) {
        double coins = 0;
        for (var entry : items.entrySet()) coins += entry.getValue() * price.applyAsDouble(entry.getKey());
        return coins;
    }

    /** Raw items one kind can pile up in this many slots before the next one finds no room. */
    static long room(long[] counts, int slots) { return room(counts, counts.length, slots); }

    private static long room(long[] counts, int level, int slots) {
        if (level == 0) return (long) STACK * slots;
        long unit = 1;
        long below = 0;
        for (int i = 0; i < level; i++) {
            unit *= counts[i];
            below += Math.ceilDiv(counts[i] - 1, STACK);
        }
        // The first stack of this form that leaves too little room for the steps before the next one.
        long used = Math.max(0, slots - below + 1);
        long held = used == 0 ? 0 : STACK * (used - 1) + 1;
        return held * unit + room(counts, level - 1, (int) (slots - used));
    }

    static boolean fights(String minion) { return MinionSkills.skillOf(minion).filter("Combat"::equals).isPresent(); }

    static double seconds(MinionTable.Minion minion, Setup setup) {
        int speed = MinionFacts.fuel(setup.fuel).map(fuel -> fuel.speed(fights(minion.name()))).orElse(0);
        for (String upgrade : setup.upgrades) speed += MinionFacts.speed(upgrade);
        return minion.seconds()[setup.tier - 1] / (1 + speed / 100.0);
    }

    /** Raw items in one harvest, the main one first. */
    static Map<String, Double> harvest(MinionTable.Minion minion, Setup setup) {
        var made = new LinkedHashMap<String, Double>();
        int times = MinionFacts.fuel(setup.fuel).map(MinionFacts.Fuel::times).orElse(1);
        var tool = MinionFacts.tool(minion.id()).filter(t -> setup.upgrades.contains(t.upgrade())
                || t.upgrade().equals(SMELTER) && setup.upgrades.contains(DWARVEN));
        double all = 0;
        for (var drop : MinionFacts.drops(minion.id())) {
            double amount = times * drop.amount();
            String item = tool.filter(t -> t.from().equals(drop.item())).map(MinionFacts.Tool::into).orElse(drop.item());
            made.merge(item, amount, Double::sum);
            all += amount;
        }
        if (setup.upgrades.contains(DIAMONDS)) made.merge("DIAMOND", DIAMOND_CHANCE * all, Double::sum);
        if (setup.upgrades.contains(SOIL) && MinionFacts.soil(minion.id())) {
            made.merge(SULPHUR, 1.0, Double::sum);
            made.merge(FRAGMENT, 1.0, Double::sum);
        }
        MinionFacts.adds(minion.id()).filter(more -> setup.upgrades.contains(more.upgrade()))
                .ifPresent(more -> made.merge(more.item(), more.amount(), Double::sum));
        return made;
    }

    /** @param hours between two visits */
    static Day day(MinionTable.Minion minion, Setup setup, double hours) {
        double harvests = 86_400 / (2 * seconds(minion, setup));
        var chains = new ArrayList<Chain>();
        var made = new LinkedHashMap<String, Double>();
        harvest(minion, setup).forEach((item, amount) -> {
            if (amount <= 0) return;
            chains.add(new Chain(item, setup.compacts(), amount * harvests / 24));
            made.put(item, amount * harvests);
        });
        if (chains.isEmpty()) return new Day(Map.of(), Map.of(), harvests, Double.POSITIVE_INFINITY);
        fill(chains, (int) Math.ceilDiv(minion.storage()[setup.tier - 1], STACK) + setup.chest);
        var items = new HashMap<String, Double>();
        for (var chain : chains) {
            chain.put(Math.min(chain.rate * hours, chain.room), 24 / hours, items);
        }
        return new Day(items, made, harvests, chains.getFirst().fullAt());
    }

    /** Gives each slot to whichever kind runs out of room next, the quickest first. */
    private static void fill(List<Chain> chains, int slots) {
        var quickest = chains.stream().sorted(Comparator.comparingDouble((Chain chain) -> -chain.rate)).toList();
        for (var chain : quickest) {
            if (slots == 0) return;
            chain.slot();
            slots--;
        }
        for (; slots > 0; slots--) {
            var next = quickest.getFirst();
            for (var chain : quickest) if (chain.fullAt() < next.fullAt()) next = chain;
            next.slot();
        }
    }

    /** What else comes with each main item, for a minion too empty to measure: raw, or in its first compacted form. */
    static Map<String, Double> beside(MinionTable.Minion minion, boolean compacted) {
        var drops = MinionFacts.drops(minion.id());
        var beside = new HashMap<String, Double>();
        for (var drop : drops.subList(Math.min(1, drops.size()), drops.size())) {
            double share = drop.amount() / drops.getFirst().amount();
            var form = compacted ? MinionFacts.up(drop.item()) : Optional.<MinionFacts.Form>empty();
            beside.put(form.map(MinionFacts.Form::item).orElse(drop.item()), share / form.map(MinionFacts.Form::count).orElse(1L));
        }
        return Map.copyOf(beside);
    }
}
