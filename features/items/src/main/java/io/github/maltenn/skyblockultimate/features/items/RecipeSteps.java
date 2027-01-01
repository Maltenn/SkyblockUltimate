package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ForgeTime;
import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.ToLongFunction;
import java.util.function.UnaryOperator;

/** Whether a recipe can be made from what is held when missing parts are crafted first. Runs on a click only. */
final class RecipeSteps {
    private static final int DEPTH = 4;
    /** Lookups for one question, so an item with many recipes cannot hold the game up. */
    private static final int BUDGET = 300;
    private static final long MOST = 1 << 20;

    /**
     * @param used held items that go in, by key
     * @param crafts what to craft first, in an order that works
     */
    record Plan(long times, Map<String, Long> used, List<Step> crafts) {}

    /**
     * @param made how many items come out, not how many crafts it takes
     * @param forge how long one job in the Forge takes, null for a craft
     */
    record Step(String key, long made, Set<String> from, Duration forge) {}

    private static final class State {
        /** Taken from what is held; below zero for what an earlier craft left over. */
        private final Map<String, Long> used;
        private final List<Step> crafts;

        State(Map<String, Long> used, List<Step> crafts) {
            this.used = new HashMap<>(used);
            this.crafts = new ArrayList<>(crafts);
        }

        void become(State other) {
            used.clear();
            used.putAll(other.used);
            crafts.clear();
            crafts.addAll(other.crafts);
        }

        /** Joins an earlier craft of the same item where the order still works: every part is made before it is used. */
        void add(Step step) {
            boolean early = true;
            boolean late = true;
            for (int i = crafts.size() - 1; i >= 0 && (early || late); i--) {
                var other = crafts.get(i);
                if (!other.key().equals(step.key())) {
                    early &= !step.from().contains(other.key());
                    late &= !other.from().contains(step.key());
                    continue;
                }
                var from = new HashSet<>(other.from());
                from.addAll(step.from());
                var both = new Step(step.key(), other.made() + step.made(), from,
                        other.forge() == null ? step.forge() : other.forge());
                if (early) crafts.set(i, both);
                else {
                    crafts.remove(i);
                    crafts.add(both);
                }
                return;
            }
            crafts.add(step);
        }
    }

    private final Recipes recipes;
    private final ToLongFunction<String> stock;
    private final Set<String> locked;
    private final boolean forge;
    private final Map<String, Long> held = new HashMap<>();
    private final Set<String> path = new HashSet<>();
    private int budget;

    /**
     * @param locked upper case ids whose recipe the player has not unlocked
     * @param forge whether a part may come out of the Forge, when it cannot be crafted
     */
    RecipeSteps(Recipes recipes, ToLongFunction<String> stock, Set<String> locked, boolean forge) {
        this.recipes = recipes;
        this.stock = stock;
        this.locked = locked;
        this.forge = forge;
    }

    static Map<String, Long> parts(Recipe recipe) {
        var parts = new LinkedHashMap<String, Long>();
        for (var input : recipe.inputs()) parts.merge(input.key(), input.count(), Long::sum);
        return parts;
    }

    /** The most crafts of this recipe up to a limit, null when not even one is possible. */
    Plan most(Recipe recipe, long limit) {
        Plan best = limit < 1 ? null : plan(recipe, 1);
        if (best == null) return null;
        long top = Math.min(limit, MOST);
        long low = 1;
        long high = 2;
        while (high <= top) {
            var next = plan(recipe, high);
            if (next == null) break;
            best = next;
            low = high;
            high *= 2;
        }
        high = Math.min(high, top + 1);
        while (high - low > 1) {
            long middle = (low + high) >>> 1;
            var next = plan(recipe, middle);
            if (next == null) high = middle;
            else {
                best = next;
                low = middle;
            }
        }
        return best;
    }

    private Plan plan(Recipe recipe, long times) {
        budget = BUDGET;
        path.clear();
        path.add(recipe.outputs().getFirst().key());
        var state = new State(Map.of(), List.of());
        for (var part : parts(recipe).entrySet()) {
            if (!take(part.getKey(), part.getValue() * times, DEPTH, state)) return null;
        }
        state.used.values().removeIf(count -> count <= 0);
        return new Plan(times, state.used, state.crafts);
    }

    private boolean take(String key, long count, int depth, State state) {
        // Nothing is made from itself: what is held of it is counted already.
        if (--budget < 0 || path.contains(key)) return false;
        long left = held.computeIfAbsent(key, stock::applyAsLong) - state.used.getOrDefault(key, 0L);
        if (left >= count) {
            state.used.merge(key, count, Long::sum);
            return true;
        }
        if (depth == 0 || locked.contains(key.toUpperCase(Locale.ROOT))) return false;
        path.add(key);
        try {
            var makers = new ArrayList<>(recipes.producing(key));
            // A craft is there at once, the Forge takes hours.
            if (forge) makers.sort(Comparator.comparing(recipe -> recipe.kind() != RecipeKind.CRAFTING));
            for (var recipe : makers) {
                boolean forged = forge && recipe.kind() == RecipeKind.FORGE;
                if (recipe.kind() != RecipeKind.CRAFTING && !forged || recipe.coins() > 0 || recipe.inputs().isEmpty()) continue;
                long each = recipe.outputs().getFirst().count();
                long missing = count - left;
                long crafts = Math.ceilDiv(missing, each);
                var trial = new State(state.used, state.crafts);
                boolean made = true;
                for (var part : parts(recipe).entrySet()) {
                    made = take(part.getKey(), part.getValue() * crafts, depth - 1, trial);
                    if (!made) break;
                }
                if (!made) continue;
                // All that was held goes in, and what the last craft makes too many is there for the next part.
                trial.used.merge(key, left - (crafts * each - missing), Long::sum);
                trial.add(new Step(key, crafts * each, parts(recipe).keySet(),
                        forged ? recipe.time().orElse(Duration.ZERO) : null));
                state.become(trial);
                return true;
            }
            return false;
        } finally {
            path.remove(key);
        }
    }

    static List<String> lines(Plan plan, ForgeTime time, UnaryOperator<String> name) {
        var lines = new ArrayList<String>();
        for (var craft : plan.crafts()) {
            if (lines.size() == 4) {
                lines.add("and " + (plan.crafts().size() - 4) + " more");
                break;
            }
            boolean forged = craft.forge() != null;
            lines.add((lines.isEmpty() ? "First " : "Then ") + (forged ? "forge " : "") + craft.made() + "\u00D7 "
                    + name.apply(craft.key()) + (forged && !craft.forge().isZero()
                            ? " \u00B7 " + SkyblockCalendar.countdown(time.duration(craft.forge())) + (craft.made() > 1 ? " each" : "") : ""));
        }
        return lines;
    }
}
