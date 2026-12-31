package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.features.foraging.HotfPerk.Cost;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class HotfCosts {
    static final String WHISPERS = "Forest Whispers";
    /** Pays for the perks of Tiers 4 to 8. No menu or tab line with its balance is known. */
    static final String DESERT = "Desert Whispers";
    static final String TOKEN = "Token of the Forest";
    static final String CENTER = "Center of the Forest";

    record Rule(String name, int cap, Double exponent, String shape, String confidence) {}

    private static Rule unknown(String name, int cap) {
        return new Rule(name, cap, null, "unknown", "unverified");
    }

    static final Map<String, Rule> RULES = Stream.of(
            new Rule("Sweep", 50, 3.0, "power", "documented"),
            new Rule("Daily Wishes", 100, null, "linear", "unverified"),
            new Rule(CENTER, 5, null, "center", "documented"),
            unknown("Strength Boost", 50), unknown("Foraging Fortune", 50),
            unknown("Speed Boost", 50), unknown("Luck of the Forest", 40),
            unknown("Deep Waters", 50), unknown("Collector", 50), unknown("Hunter's Luck", 50),
            unknown("250 Gifts", -1), unknown("Efficient Forager", -1))
            .collect(Collectors.toUnmodifiableMap(Rule::name, Function.identity()));

    private HotfCosts() {}

    static String key(String name) {
        return name.strip().replace('\u2019', '\'');
    }

    static Rule rule(String name) {
        String key = key(name);
        return RULES.getOrDefault(key, unknown(key, -1));
    }

    record Plan(String name, int level, Optional<Long> paid, List<Optional<Cost>> remaining, String mismatch) {
        Optional<Cost> next() {
            return remaining.isEmpty() ? Optional.empty() : remaining.getFirst();
        }

        Optional<Long> nextN(int count) {
            return sum(remaining.subList(0, Math.min(count, remaining.size())));
        }

        Optional<Long> toMax() {
            return sum(remaining);
        }

        String percent() {
            if (paid.isEmpty() || toMax().isEmpty()) return "?";
            double total = paid.get().doubleValue() + toMax().get();
            return total == 0 ? "?" : (int) (paid.get() * 100.0 / total) + "%";
        }

        String affordable(long whispers, long tokens) {
            int count = 0;
            for (var step : remaining) {
                if (step.isEmpty()) return "?";
                Cost cost = step.get();
                if (cost.currency().equals(DESERT)) return "?";
                boolean token = cost.currency().equals(TOKEN);
                long have = token ? tokens : whispers;
                if (cost.amount() > 0 && have < 0) return "?";
                if (cost.amount() > 0 && have < cost.amount()) break;
                if (token) tokens -= cost.amount();
                else whispers -= cost.amount();
                count++;
            }
            return Integer.toString(count);
        }
    }

    private static Optional<Long> sum(List<Optional<Cost>> steps) {
        long total = 0;
        for (var step : steps) {
            if (step.isEmpty()) return Optional.empty();
            Cost cost = step.get();
            // A sum is in Forest Whispers: one level of the other kind leaves it open.
            if (cost.currency().equals(DESERT)) return Optional.empty();
            if (cost.currency().equals(WHISPERS)) {
                if (Long.MAX_VALUE - total < cost.amount()) return Optional.empty();
                total += cost.amount();
            }
        }
        return Optional.of(total);
    }

    private static Cost price(Rule rule, Double power, int target, Cost lore) {
        if (rule.shape().equals("center")) {
            return switch (target) {
                case 1 -> new Cost(0, WHISPERS);
                case 2 -> new Cost(50_000, WHISPERS);
                case 3 -> new Cost(100_000, WHISPERS);
                // Levels four and five cost Desert Whispers, known only from the menu.
                default -> null;
            };
        }
        if (target == 1) return new Cost(1, TOKEN);
        // The sources disagree on Daily Wishes. Use only a visible fixed step.
        if (rule.shape().equals("linear")) return lore != null && lore.currency().equals(WHISPERS) ? lore : null;
        if (power == null) return null;
        double amount = Math.pow(target + 1, power);
        return amount < Long.MAX_VALUE ? new Cost((long) amount, WHISPERS) : null;
    }

    static Plan plan(HotfPerk perk, Optional<Double> learned) {
        Rule rule = rule(perk.name());
        int cap = perk.max() > 0 ? perk.max() : rule.cap();
        int level = perk.state() == HotfPerk.State.LOCKED ? 0 : perk.level();
        Cost lore = perk.cost();
        if (cap > 0 && level == cap + 1) level = cap;
        if (level < 0 || cap <= 0 || level > cap || (level == cap && lore != null)) {
            return new Plan(rule.name(), level, Optional.empty(), List.of(Optional.ofNullable(lore), Optional.empty()),
                    level == cap && cap > 0 ? rule.name() + " price at cap" : "");
        }
        List<Optional<Cost>> steps = new ArrayList<>();
        Double power = learned.orElse(rule.exponent());
        for (int target = 1; target <= cap; target++) {
            steps.add(Optional.ofNullable(price(rule, power, target, lore)));
        }
        String mismatch = "";
        if (lore != null) {
            Cost expected = price(rule, rule.exponent() == null ? power : rule.exponent(), level + 1, lore);
            if (expected != null && !expected.equals(lore)) {
                mismatch = rule.name() + " L" + level + " expected " + expected.amount() + " " + expected.currency()
                        + ", saw " + lore.amount() + " " + lore.currency();
            }
            steps.set(level, Optional.of(lore));
        }
        return new Plan(rule.name(), level, sum(steps.subList(0, level)), List.copyOf(steps.subList(level, cap)), mismatch);
    }

    static List<Plan> cheapest(Collection<Plan> plans) {
        return plans.stream().filter(p -> p.next().filter(c -> c.currency().equals(WHISPERS)
                        && c.amount() > 0).isPresent())
                .sorted(Comparator.comparingLong((Plan p) -> p.next().orElseThrow().amount()).thenComparing(Plan::name))
                .toList();
    }

    static Optional<Long> total(Map<String, Plan> plans, boolean future) {
        if (!plans.keySet().containsAll(RULES.keySet().stream().filter(k -> !k.equals(CENTER)).toList())) {
            return Optional.empty();
        }
        long total = 0;
        for (Plan plan : plans.values()) {
            if (plan.name().equals(CENTER)) continue;
            var amount = future ? plan.toMax() : plan.paid();
            if (amount.isEmpty() || Long.MAX_VALUE - total < amount.get()) return Optional.empty();
            total += amount.get();
        }
        return Optional.of(total);
    }
}
