package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.CraftPlanBook.*;

import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.Function;

/** One pass per refresh. Targets reserve stock in list order. Presets always see the original stock. */
final class CraftPlanner {
    record Stock(long amount, String mark, String age) {
        Stock {
            amount = Math.max(0, amount);
        }

        /** How the amount is said: "~" for an old reading, a word while the sacks were never read. */
        String prefix() {
            return uncertain() ? "maybe " : mark;
        }

        boolean uncertain() {
            return mark.equals("?");
        }

        String suffix() {
            return age.isEmpty() ? "" : " · " + age + " old";
        }
    }

    static Function<Item, Stock> stock(CraftPlanBook book, Saved open, Map<Integer, SkyblockItem> inventory,
                                       SackStock sacks, long now, long minutes) {
        var ids = new HashMap<String, Long>();
        var names = new HashMap<String, Long>();
        if (inventory != null) {
            for (var stack : inventory.values()) {
                ids.merge(stack.id(), (long) stack.count(), CraftPlanner::add);
                names.merge(stack.name(), (long) stack.count(), CraftPlanner::add);
            }
        }
        return item -> {
            if (open != null) {
                var live = count(open, item, true).or(() -> count(open, item, false));
                if (live.isPresent()) return new Stock(live.get().amount(), "", "");
            }
            long held = item.id().map(ids::get).orElse(names.getOrDefault(item.name(), 0L));
            if (inventory != null && sacks != null) {
                var entry = item.id().flatMap(sacks::forItem).or(() -> sacks.forName(item.name()));
                if (entry.isPresent()) {
                    var e = entry.get();
                    return new Stock(add(held, Math.max(0, e.amount())), e.exact() ? "" : "~", "");
                }
            }
            if (minutes > 0) {
                var saved = book.latest(item);
                if (saved.isPresent()) {
                    long age = now - saved.get().seen();
                    if (age >= 0 && age <= minutes * 60000) {
                        return new Stock(saved.get().amount(), "~", SackCard.age(age));
                    }
                }
            }
            return new Stock(inventory == null ? 0 : held, "?", "");
        };
    }

    record Missing(Item item, long units, Stock stock) {}
    record Quote(OptionalDouble coins, String hint) {}
    record Target(String name, boolean resolved, long goal, long crafts, List<Missing> missing,
                  Map<String, Long> first, Set<String> forged, List<String> locks, Stock weakest, String hint, Quote cost) {
        boolean done() {
            return resolved && crafts == 0;
        }

        boolean ready() {
            return resolved && !done() && missing.isEmpty() && locks.isEmpty() && !weakest.uncertain();
        }
    }
    record Plan(List<Target> targets, List<Missing> missing, Quote cost, int errors) {}
    private static final String UNSURE = "open your sacks once";

    record Preset(long crafts, String status, boolean ready) {
        /** The sacks were never read, so the answer can be wrong. */
        boolean unsure() {
            return status.equals(UNSURE) || status.startsWith("maybe ");
        }
    }

    record Presets(List<Preset> rows, int errors) {}

    private final CraftPlanBook book;
    private final Function<Item, Stock> stock;
    private final Function<String, Optional<String>> lookup;
    private final Function<String, OptionalDouble> price;
    private final Valuation valuation;
    private final boolean cost;
    private final Map<String, Stock> counts = new HashMap<>();
    private final Map<String, Long> pool = new HashMap<>();

    CraftPlanner(CraftPlanBook book, Function<Item, Stock> stock, Function<String, Optional<String>> lookup,
                 Function<String, OptionalDouble> price, Valuation valuation, boolean cost) {
        this.book = book;
        this.stock = stock;
        this.lookup = lookup;
        this.price = price;
        this.valuation = valuation;
        this.cost = cost;
    }

    private Item resolve(Item item) {
        if (item.id().isPresent()) return item;
        var id = book.resolve(item.name(), lookup).flatMap(r -> r.item().id()).or(() -> lookup.apply(item.name()));
        return new Item(item.name(), id);
    }

    private Stock have(Item item) {
        return counts.computeIfAbsent(item.key(), ignored -> stock.apply(item));
    }

    private long reserve(Item item, long need) {
        long left = pool.getOrDefault(item.key(), have(item).amount());
        pool.put(item.key(), Math.max(0, left - need));
        return Math.max(0, need - left);
    }

    /** A recipe that makes several leaves units over. Later steps use them first. */
    private void leftover(Item item, long crafts, long output, long used) {
        pool.merge(item.key(), Math.max(0, product(crafts, output) - used), CraftPlanner::add);
    }

    Plan plan(PinList pins, int depth) {
        pool.clear();
        var targets = new ArrayList<Target>();
        var all = new LinkedHashMap<String, Missing>();
        long coins = 0;
        for (var pin : pins.pins()) {
            var recipe = book.resolve(pin.query(), lookup);
            if (recipe.isEmpty()) {
                String hint = book.unlock(pin.query()).map(u -> "unlocks at " + u.label()).orElse("open its recipe once");
                targets.add(new Target(pin.query(), false, 0, 0, List.of(), Map.of(), Set.of(), List.of(),
                        new Stock(0, "?", ""), hint, new Quote(OptionalDouble.empty(), "")));
                continue;
            }
            var r = recipe.get();
            long goal = pin.goal().orElse(r.output());
            var item = resolve(r.item());
            long shortfall = reserve(item, goal);
            long crafts = Math.ceilDiv(shortfall, r.output());
            var branch = new Branch();
            branch.expand(r, crafts, depth);
            leftover(item, crafts, r.output(), shortfall);
            var leaves = List.copyOf(branch.leaves.values());
            leaves.forEach(m -> merge(all, m));
            targets.add(new Target(r.item().name(), true, goal, crafts, leaves, branch.first, Set.copyOf(branch.forged),
                    List.copyOf(branch.locks), branch.weakest, "", quote(leaves, branch.coins)));
            coins = add(coins, branch.coins);
        }
        var missing = List.copyOf(all.values());
        return new Plan(List.copyOf(targets), missing, quote(missing, coins), pins.errors());
    }

    private final class Branch {
        private final Map<String, Missing> leaves = new LinkedHashMap<>();
        private final Map<String, Long> first = new LinkedHashMap<>();
        /** The steps, and the target itself, that need the Forge. */
        private final Set<String> forged = new HashSet<>();
        private final List<String> locks = new ArrayList<>();
        private final Set<String> ancestors = new HashSet<>();
        private Stock weakest = new Stock(0, "", "");
        /** What the Forge itself asks for. */
        private long coins;

        void expand(Recipe recipe, long crafts, int depth) {
            if (crafts == 0) return;
            String name = recipe.item().name();
            ancestors.add(name);
            if (recipe.forge()) forged.add(name);
            if (recipe.coins() > 0) coins = add(coins, product(crafts, recipe.coins()));
            if (recipe.locked()) {
                String label = book.unlock(name).map(CraftPlanUnlocks.Unlock::label).orElse(name);
                if (!locks.contains(label)) locks.add(label);
            }
            for (var material : recipe.materials()) {
                var item = resolve(material.item());
                var available = have(item);
                if (available.uncertain() || (!weakest.uncertain() && !available.mark().isEmpty())) weakest = available;
                long shortfall = reserve(item, product(crafts, material.perCraft()));
                if (shortfall == 0) continue;
                var child = depth == 0 ? Optional.<Recipe>empty() : item.id().flatMap(id -> book.resolve(id, lookup))
                        .or(() -> book.resolve(item.name(), lookup)).filter(r -> !ancestors.contains(r.item().name()));
                if (child.isEmpty()) {
                    merge(leaves, new Missing(item, shortfall, available));
                } else {
                    var next = child.get();
                    long times = Math.ceilDiv(shortfall, next.output());
                    expand(next, times, depth - 1);
                    leftover(item, times, next.output(), shortfall);
                    first.merge(next.item().name(), times, CraftPlanner::add);
                }
            }
            ancestors.remove(name);
        }
    }

    private static void merge(Map<String, Missing> leaves, Missing m) {
        leaves.merge(m.item().key(), m, (a, b) -> new Missing(a.item(), add(a.units(), b.units()), a.stock()));
    }

    private Quote quote(List<Missing> leaves, long coins) {
        if (!cost || leaves.isEmpty() && coins == 0) return new Quote(OptionalDouble.empty(), "");
        if (valuation == Valuation.NPC && !leaves.isEmpty()) return new Quote(OptionalDouble.empty(), "no Bazaar on this profile");
        double total = coins;
        for (var m : leaves) {
            var unit = m.item().id().map(price).orElse(OptionalDouble.empty());
            total += unit.orElse(0) * m.units();
            if (unit.orElse(0) <= 0 || !Double.isFinite(total)) {
                return new Quote(OptionalDouble.empty(), "no price: " + m.item().name());
            }
        }
        return new Quote(OptionalDouble.of(total), "");
    }

    Presets presets(Recipe recipe, PinList amounts) {
        var rows = new ArrayList<Preset>();
        int errors = amounts.errors();
        for (var pin : amounts.pins()) {
            // Reuse PinList's exact whole-number and suffix rules.
            var amount = PinList.parse("craft:" + pin.query()).pins().getFirst().goal();
            if (amount.isEmpty()) errors++;
            else if (rows.size() < 4) rows.add(check(recipe, amount.getAsLong()));
        }
        return new Presets(List.copyOf(rows), errors);
    }

    private Preset check(Recipe recipe, long crafts) {
        int shorts = 0;
        String status = "";
        boolean uncertain = false;
        String ready = "Ready";
        for (var m : recipe.materials()) {
            var available = have(resolve(m.item()));
            uncertain |= available.uncertain();
            if (available.mark().equals("~")) ready = "~ Ready" + available.suffix();
            long missing = product(crafts, m.perCraft()) - available.amount();
            if (missing > 0 && shorts++ == 0) {
                status = "Short " + available.mark() + Format.shortNumber(missing) + " " + m.item().name() + available.suffix();
            }
        }
        if (shorts > 0) return new Preset(crafts, status + (shorts > 1 ? " +" + (shorts - 1) + " more" : ""), false);
        if (uncertain) return new Preset(crafts, UNSURE, false);
        return new Preset(crafts, ready, true);
    }

    static long add(long a, long b) {
        return Long.MAX_VALUE - a < b ? Long.MAX_VALUE : a + b;
    }

    private static long product(long a, long b) {
        return Long.MAX_VALUE / b < a ? Long.MAX_VALUE : a * b;
    }
}
