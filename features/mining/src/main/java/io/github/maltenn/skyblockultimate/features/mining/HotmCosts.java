package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.features.mining.HotmPerk.Cost;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** Prices indexed by destination rank. See docs/game/mining.md for the three independent checksums. */
final class HotmCosts {
    static final String CORE = "Core of the Mountain";
    static final String TOKEN = "Token of the Mountain";
    private static final List<Cost> CORE_STEPS = List.of(
            new Cost(0, "Mithril Powder"), new Cost(50_000, "Mithril Powder"),
            new Cost(100_000, "Mithril Powder"), new Cost(200_000, "Gemstone Powder"),
            new Cost(300_000, "Gemstone Powder"), new Cost(400_000, "Gemstone Powder"),
            new Cost(500_000, "Gemstone Powder"), new Cost(750_000, "Glacite Powder"),
            new Cost(1_000_000, "Glacite Powder"), new Cost(1_250_000, "Glacite Powder"));

    record Rule(String powder, int cap, double exponent, int offset, String confidence) {
        Rule(String powder, int cap, double exponent) {
            this(powder, cap, exponent, 1, "documented");
        }

        Cost price(int target) {
            if (this == CORE_RULE) {
                return CORE_STEPS.get(target - 1);
            }
            if (target == 1) {
                return new Cost(1, TOKEN);
            }
            return new Cost((long) Math.pow(target + offset, exponent), powder + " Powder");
        }
    }

    private static final Rule CORE_RULE = new Rule("Mixed", CORE_STEPS.size(), 0);
    static final Map<String, Rule> RULES = Map.ofEntries(
            Map.entry("Mining Speed", new Rule("Mithril", 50, 3)),
            Map.entry("Mining Fortune", new Rule("Mithril", 50, 3.05)),
            Map.entry("Titanium Insanium", new Rule("Mithril", 50, 3.1)),
            Map.entry("Luck of the Cave", new Rule("Mithril", 45, 3.07)),
            Map.entry("Efficient Miner", new Rule("Mithril", 100, 2.6)),
            Map.entry("Quick Forge", new Rule("Mithril", 20, 3.2)),
            Map.entry("Old School", new Rule("Gemstone", 20, 4)),
            Map.entry("Professional", new Rule("Gemstone", 140, 2.3)),
            Map.entry("Gem Lover", new Rule("Gemstone", 20, 4)),
            Map.entry("Seasoned Mineman", new Rule("Gemstone", 100, 2.3)),
            Map.entry("Blockhead", new Rule("Gemstone", 20, 4)),
            Map.entry("Subterranean Fisher", new Rule("Gemstone", 40, 3.07)),
            Map.entry("Keep It Cool", new Rule("Gemstone", 50, 3.07)),
            Map.entry("Lonesome Miner", new Rule("Gemstone", 45, 3.07)),
            Map.entry("Great Explorer", new Rule("Gemstone", 20, 4)),
            Map.entry("Speedy Mineman", new Rule("Gemstone", 50, 3.2)),
            Map.entry("Powder Buff", new Rule("Gemstone", 50, 3.2)),
            Map.entry("Fortunate Mineman", new Rule("Gemstone", 50, 3.2)),
            Map.entry("No Stone Unturned", new Rule("Glacite", 50, 3.05)),
            Map.entry("Strong Arm", new Rule("Glacite", 100, 2.3)),
            Map.entry("Steady Hand", new Rule("Glacite", 100, 2.6)),
            Map.entry("Warm Hearted", new Rule("Glacite", 50, 3.1)),
            Map.entry("Surveyor", new Rule("Glacite", 20, 4)),
            Map.entry("Metal Head", new Rule("Glacite", 20, 4)),
            Map.entry("Rags to Riches", new Rule("Glacite", 50, 3.05)),
            Map.entry("Eager Adventurer", new Rule("Glacite", 100, 2.3)),
            Map.entry("Crystalline", new Rule("Glacite", 50, 3.3)),
            Map.entry("Gifts from the Departed", new Rule("Glacite", 100, 2.45)),
            Map.entry("Dead Man's Chest", new Rule("Glacite", 50, 3.2)),
            Map.entry("Vanguard Seeker", new Rule("Glacite", 50, 3.1)),
            Map.entry("Mole", new Rule("Gemstone", 200, 2.17883, 1, "unverified")),
            Map.entry("Mining Master", new Rule("Glacite", 10, 5, 7, "unverified")),
            Map.entry(CORE, CORE_RULE));

    /** Every documented price, made once: a plan is a view of them unless the lore says otherwise. */
    private static final Map<String, List<Cost>> STEPS = RULES.entrySet().stream()
            .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, e -> prices(e.getValue(), e.getValue().cap())));

    private HotmCosts() {}

    private static List<Cost> prices(Rule rule, int cap) {
        Cost[] steps = new Cost[cap];
        for (int i = 0; i < cap; i++) {
            steps[i] = rule.price(i + 1);
        }
        return List.of(steps);
    }

    static String key(String name) {
        return switch (name) {
            case "Old-School" -> "Old School";
            case "Warm Heart" -> "Warm Hearted";
            default -> name;
        };
    }

    /** @param unlockable the perk is locked and its menu says that a click with a token unlocks it */
    record Plan(String name, boolean known, List<Cost> paid, List<Cost> remaining, String mismatch, boolean unlockable) {
        Plan(String name, boolean known, List<Cost> paid, List<Cost> remaining, String mismatch) {
            this(name, known, paid, remaining, mismatch, false);
        }

        Cost next() {
            return remaining.isEmpty() ? null : remaining.getFirst();
        }

        long spent() {
            return powder(paid);
        }

        long toMax() {
            return powder(remaining);
        }

        private static long powder(List<Cost> steps) {
            long sum = 0;
            for (Cost step : steps) {
                if (!step.currency().equals(TOKEN)) sum += step.amount();
            }
            return sum;
        }

        String percent() {
            long spent = spent();
            long total = spent + toMax();
            return total == 0 ? "?" : spent * 100 / total + "%";
        }

        String affordable(Map<String, Long> balances) {
            if (!known) {
                return "?";
            }
            Map<String, Long> left = new TreeMap<>(balances);
            int count = 0;
            for (Cost step : remaining) {
                if (step.amount() > 0) {
                    Long have = left.get(step.currency());
                    if (have == null) {
                        return "?";
                    }
                    if (have < step.amount()) {
                        break;
                    }
                    left.put(step.currency(), have - step.amount());
                }
                count++;
            }
            return Integer.toString(count);
        }
    }

    static Plan plan(HotmPerk perk) {
        String name = key(perk.name());
        Rule rule = RULES.get(name);
        int level = perk.state() == HotmPerk.State.LOCKED ? 0 : perk.level();
        // A displayed bonus above the explicit cap cannot be a paid rank.
        if (perk.max() > 0 && level == perk.max() + 1 && rule != CORE_RULE) {
            level = perk.max();
        }
        Cost observed = perk.cost();
        int cap = perk.max() > 0 ? perk.max() : rule == null ? -1 : rule.cap();
        if (rule == null || level < 0 || level > cap || cap > 999 || (rule == CORE_RULE && cap > rule.cap())) {
            return new Plan(name, false, List.of(), observed == null ? List.of() : List.of(observed), "");
        }
        List<Cost> steps = cap == rule.cap() ? STEPS.get(name) : prices(rule, cap);
        // Blue Cheese Goblin Omelette lends every perk a level. The menu then asks the price of the very level it shows.
        if (rule != CORE_RULE && level >= 2 && steps.get(level - 1).equals(observed)) level--;
        String mismatch = "";
        if (observed != null) {
            Cost expected = level == cap ? null : steps.get(level);
            if (!observed.equals(expected)) {
                mismatch = name + " L" + level + " expected " + describe(expected) + ", saw " + describe(observed);
                if (level == cap) {
                    return new Plan(name, false, List.of(), List.of(observed), mismatch);
                }
                steps = new ArrayList<>(steps);
                steps.set(level, observed);
                steps = List.copyOf(steps);
            }
        }
        return new Plan(name, true, steps.subList(0, level), steps.subList(level, cap), mismatch,
                perk.state() == HotmPerk.State.LOCKED && perk.unlockable());
    }

    static String describe(Cost cost) {
        return cost == null ? "max" : HotmCost.format(cost.amount()) + " " + cost.currency();
    }

    /** The line of a perk in the list of the cheapest, or empty when its next level costs no powder. */
    static String priced(Plan plan) {
        Cost next = plan.next();
        return next != null && next.currency().endsWith(" Powder") && next.amount() > 0
                ? plan.name() + " " + describe(next) : "";
    }
}
