package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.features.items.AccessoryAdvice.Position;
import io.github.maltenn.skyblockultimate.features.items.AccessoryBag.Owned;
import io.github.maltenn.skyblockultimate.features.items.AccessoryNeed.State;
import io.github.maltenn.skyblockultimate.features.items.AccessoryRoutes.Route;
import java.util.*;

/**
 * Every way to more Accessory Power for one look at the bag and the market. Each line of accessories gets its steps
 * in the order that pays, and every step begins where the one before it ended. The best of all lines come first.
 */
final class AccessorySteps {
    /** Rarely pays off to recombobulate a piece that is bought anew soon: only when that is this much dearer per point. */
    private static final double SOON = 3;
    private static final int LONGEST = 12;

    enum Way { BUY, CRAFT, RECOMB,
        /** A collection or level comes first. */
        LOCKED,
        /** No coins buy it. */
        EARN }

    /** A piece as it is at some point of the plan. {@code ap} is what it gives. */
    record Held(String id, boolean recomb, int ap) {}

    /**
     * @param held what the player has before it, null for a new accessory
     * @param target what they have after it. The same piece for a recombobulator
     * @param route null for a recombobulator
     * @param coins empty while nobody knows
     */
    record Step(Line line, Way way, Held held, Held target, Route route, OptionalDouble coins, State state) {
        int gain() { return target.ap() - (held == null ? 0 : held.ap()); }
        double rate() { return coins.isPresent() ? coins.getAsDouble() / gain() : Double.POSITIVE_INFINITY; }
        boolean needsSlot() { return held == null; }
        String id() { return way == Way.RECOMB ? "recomb:" + target.id() : target.id(); }
        /** What this way asks for, met or not. */
        List<AccessoryNeed> needs() {
            if (route == null) return List.of();
            var needs = new ArrayList<>(route.use());
            var craft = way == Way.BUY ? null : route.shown();
            if (craft != null) needs.addAll(craft.needs());
            return AccessoryNeed.highest(needs);
        }
        /** How far the least advanced of the missing needs is, 0 for one that nobody can count. */
        private double share() {
            double least = 1;
            for (var need : needs()) if (need.state() == State.MISSING) least = Math.min(least, Math.max(0, need.share()));
            return least;
        }
        /** Whether it can be done with coins alone, now. */
        boolean open() { return way != Way.LOCKED && way != Way.EARN; }
    }

    /**
     * One line of accessories, such as Speed Talisman to Speed Artifact: only its best one counts.
     *
     * @param key the accessory that is owned or missing, by its name when nobody knows its id
     * @param known whether it is an id
     * @param owned null for one that is missing
     * @param name as the bag shows it
     * @param hint what the bag says about getting it or the next tier
     * @param steps what coins do for it, one after the other
     * @param next what needs more than coins after those, null for none
     */
    record Line(String key, boolean known, Position position, Owned owned, String name, String hint, List<Step> steps, Step[] after) {
        /** Two lines are the same only when they are one. */
        @Override public boolean equals(Object other) { return this == other; }
        @Override public int hashCode() { return key.hashCode(); }

        Step next() { return after[0]; }
        Held held() { return owned == null ? null : new Held(owned.id(), owned.recomb(), owned.mp()); }
    }

    final AccessoryRoutes routes;
    final Map<String, Owned> owned = new HashMap<>();
    final Map<String, Position> latest = new HashMap<>();
    final List<Line> lines = new ArrayList<>();
    /** All open steps, best first. A step stands behind the ones of its line it builds on. */
    final List<Step> ranked;
    private final AccessoryChains chains = AccessoryChains.bundled();
    private final ItemUpgrades items;
    private final Prices prices;
    private final OptionalDouble recombobulator;
    private final boolean recombs;

    AccessorySteps(AccessoryBook book, AccessoryRoutes routes, Prices prices, ItemUpgrades items, boolean recombs) {
        this.routes = routes;
        this.prices = prices;
        this.items = items;
        this.recombs = recombs;
        recombobulator = coins(routes.offer(AccessoryAdvice.RECOMBOBULATOR).map(AccessoryRoutes.Offer::coins).orElse(-1.0));
        for (var page : book.pages.values()) {
            for (var item : page.owned()) {
                var position = new Position(page.page(), item.slot());
                var other = latest.get(item.id());
                if (other != null && !newer(book, position, item, other, owned.get(item.id()))) continue;
                latest.put(item.id(), position);
                owned.put(item.id(), item);
            }
        }
        var seen = new HashSet<String>();
        for (var item : owned.values()) {
            if (!Collections.disjoint(owned.keySet(), chains.higher(item.id()))) continue;
            seen.addAll(chains.family(item.id()));
            lines.add(line(item.id(), true, latest.get(item.id()), item, name(item.id()), item.hint()));
        }
        for (var page : book.pages.values()) {
            for (var dye : page.missing()) {
                String id = id(dye);
                var position = new Position(page.page(), dye.slot());
                if (!id.isEmpty() && !seen.add(id)) continue;
                if (id.isEmpty() && !seen.add(dye.name())) continue;
                seen.addAll(chains.family(id));
                lines.add(line(id.isEmpty() ? dye.name() : id, !id.isEmpty(), position, null, dye.name(), dye.howTo()));
            }
        }
        ranked = merged(lines.stream().map(Line::steps).toList());
    }

    String id(AccessoryBag.Missing dye) {
        return dye.id().isEmpty() ? prices.idForName(dye.name()).orElse("") : dye.id();
    }

    /** A page read earlier can still list an accessory that has moved, and a second copy adds nothing. */
    private static boolean newer(AccessoryBook book, Position position, Owned item, Position other, Owned known) {
        int read = Long.compare(book.times.getOrDefault(position.page(), 0L), book.times.getOrDefault(other.page(), 0L));
        return read > 0 || read == 0 && item.mp() > known.mp();
    }

    private Line line(String key, boolean known, Position position, Owned item, String name, String hint) {
        var line = new Line(key, known, position, item, name, hint, new ArrayList<>(), new Step[1]);
        Held now = line.held();
        // Without its own line about the power, a Special one could be anything.
        if (item != null && item.estimated() && item.mp() <= 0) return line;
        while (line.steps().size() < LONGEST) {
            var step = best(line, now);
            if (step == null) break;
            line.steps().add(step);
            now = step.target();
            if (routes.npc) break;
        }
        if (!routes.npc || line.steps().isEmpty()) line.after()[0] = after(line, now);
        return line;
    }

    /** What the line can become from here. The bag names no next tier for the last one. */
    Set<String> targets(Line line, Held now) {
        if (now == null) return line.known() ? chains.family(line.key()) : Set.of();
        if (line.owned() != null && line.owned().hint().isEmpty()) return Set.of();
        return chains.higher(now.id());
    }

    private Step best(Line line, Held now) {
        Step best = null, unpriced = null;
        for (String target : targets(line, now)) {
            var step = open(line, now, target);
            if (step == null) continue;
            if (step.coins().isEmpty()) {
                if (unpriced == null || closer(step, unpriced)) unpriced = step;
            } else if (best == null || ORDER.compare(step, best) < 0) best = step;
        }
        if (routes.npc && best == null) best = unpriced;
        var recomb = recomb(line, now);
        if (recomb == null || recomb.coins().isEmpty()) return best == null ? recomb : best;
        // A piece bought in its place takes the recombobulator with it.
        if (best == null || recomb.rate() < best.rate() && (best.way() == Way.CRAFT && best.route().craft().keeps()
                || best.rate() > SOON * recomb.rate())) return recomb;
        return best;
    }

    private static boolean closer(Step a, Step b) {
        int steps = Integer.compare(a.route().craft().steps().size(), b.route().craft().steps().size());
        return steps < 0 || steps == 0 && a.gain() < b.gain();
    }

    /** The better of buying and making it, null when neither is open or it would not help. */
    Step open(Line line, Held now, String target) {
        var route = routes.route(now == null ? null : now.id(), target);
        if (!route.usable()) return null;
        Step best = null;
        int before = now == null ? 0 : now.ap();
        var craft = route.craft();
        // Without a market the tiers come one after the other: a ring that asks for its talisman is a later step.
        boolean below = routes.npc && craft != null && chains.family(target).stream()
                .anyMatch(tier -> !tier.equals(now == null ? "" : now.id()) && craft.parts().containsKey(tier));
        if (craft != null && !below && (craft.known() || routes.npc)) {
            var held = made(now, target, craft);
            if (held.ap() > before) best = new Step(line, Way.CRAFT, now, held, route, coins(craft.coins()),
                    AccessoryNeed.worst(List.of(new AccessoryNeed("", AccessoryNeed.worst(craft.needs()), "", 0),
                            new AccessoryNeed("", AccessoryNeed.worst(route.use()), "", 0))));
        }
        if (route.offer().isPresent()) {
            var held = new Held(target, false, AccessoryPower.forecast(items, target));
            var buy = new Step(line, Way.BUY, now, held, route, coins(route.buying()), AccessoryNeed.worst(route.use()));
            if (held.ap() > before && (best == null || ORDER.compare(buy, best) < 0)) best = buy;
        }
        return best;
    }

    /** What crafting this gives. A recombobulator stays on when the piece itself goes into the grid. */
    private Held made(Held now, String target, AccessoryRoutes.Craft craft) {
        boolean keeps = now != null && now.recomb() && craft != null && craft.keeps();
        return new Held(target, keeps, keeps ? AccessoryPower.forecastRecombed(items, target) : AccessoryPower.forecast(items, target));
    }

    private Step recomb(Line line, Held now) {
        if (!recombs || now == null || now.recomb() || !items.facts(now.id()).flatMap(CatalogFacts::recombobulatable).orElse(true)) return null;
        var rarity = line.owned() != null && line.owned().id().equals(now.id()) ? line.owned().rarity()
                : Optional.of(items.facts(now.id()).flatMap(CatalogFacts::tier).orElse(Rarity.COMMON));
        int gain = rarity.map(r -> AccessoryPower.recomb(r, now.id())).orElse(0);
        return gain <= 0 ? null : new Step(line, Way.RECOMB, now, new Held(now.id(), true, now.ap() + gain), null,
                recombobulator, State.MET);
    }

    /** What is left once coins have done their part: something to unlock, else something to earn. */
    private Step after(Line line, Held now) {
        Step locked = null, earn = null;
        int before = now == null ? 0 : now.ap();
        for (String target : targets(line, now)) {
            var route = routes.route(now == null ? null : now.id(), target);
            var held = made(now, target, route.shown());
            if (held.ap() <= before) continue;
            var later = route.later() != null ? route.later() : route.usable() ? null : route.craft();
            if (later != null || !route.usable()) {
                double coins = later != null && later.known() && (route.offer().isEmpty() || later.coins() < route.buying())
                        ? later.coins() : route.buying();
                if (!route.usable() || route.offer().isEmpty()) {
                    var step = new Step(line, Way.LOCKED, now, held, route, coins(coins), State.MISSING);
                    if (locked == null || NEAR.compare(step, locked) < 0) locked = step;
                    continue;
                }
            }
            if (route.coins() >= 0) continue;
            var step = new Step(line, Way.EARN, now, held, route, OptionalDouble.empty(), State.MISSING);
            if (earn == null || step.gain() < earn.gain()) earn = step;
        }
        if (locked != null) return locked;
        if (earn != null || !line.steps().isEmpty() || now != null) return earn;
        // Nobody knows more about it than its name in the bag.
        return new Step(line, Way.EARN, null, new Held(line.key(), false, 0), null, OptionalDouble.empty(), State.MISSING);
    }

    /** The way to the most this line can give, in one go. Null when it is at its best. */
    Step most(Line line) {
        Held now = line.held();
        Step best = null;
        for (String target : targets(line, now)) {
            var step = open(line, now, target);
            if (step == null || step.coins().isEmpty() && !routes.npc) {
                var route = routes.route(now == null ? null : now.id(), target);
                var held = made(now, target, route.shown());
                if (held.ap() <= (now == null ? 0 : now.ap())) continue;
                boolean locked = route.later() != null || !route.usable();
                step = new Step(line, locked ? Way.LOCKED : Way.EARN, now, held, route,
                        locked && route.later() != null ? coins(route.later().coins()) : OptionalDouble.empty(), State.MISSING);
            }
            if (best == null || step.gain() > best.gain() || step.gain() == best.gain() && ORDER.compare(step, best) < 0) best = step;
        }
        return best != null ? best : recomb(line, now);
    }

    static OptionalDouble coins(double coins) {
        return coins >= 0 ? OptionalDouble.of(coins) : OptionalDouble.empty();
    }

    static final Comparator<Step> ORDER = Comparator.comparingDouble(Step::rate)
            .thenComparing(Comparator.comparingInt(Step::gain).reversed()).thenComparing(Step::id);

    /** Closest to being unlocked first, as far as anybody can tell. */
    static final Comparator<Step> NEAR = Comparator.comparingDouble((Step step) -> -step.share())
            .thenComparing(step -> step.coins().isEmpty()).thenComparing(step -> step.coins().isEmpty() ? step.gain() : 0).thenComparing(ORDER);

    /** Always the best first step of what is left of each line: a step never stands before the one it builds on. */
    private static List<Step> merged(List<List<Step>> lines) {
        record Turn(Step step, Iterator<Step> rest) {}
        var result = new ArrayList<Step>();
        var turns = new PriorityQueue<Turn>(Comparator.comparing(Turn::step, ORDER));
        for (var line : lines) {
            var steps = line.iterator();
            if (steps.hasNext()) turns.add(new Turn(steps.next(), steps));
        }
        while (!turns.isEmpty()) {
            var turn = turns.poll();
            result.add(turn.step());
            if (turn.rest().hasNext()) turns.add(new Turn(turn.rest().next(), turn.rest()));
        }
        return result;
    }

    /** What these coins buy, best first. Two steps of one line in a row become one: nobody buys a ring to replace it. */
    List<Step> within(double budget, int free) {
        var taken = new LinkedHashMap<Line, List<Step>>();
        var closed = new HashSet<Line>();
        for (var step : ranked) {
            if (closed.contains(step.line())) continue;
            if (step.coins().isEmpty() || step.needsSlot() && free <= 0 || step.coins().getAsDouble() > budget) {
                closed.add(step.line());
                continue;
            }
            budget -= step.coins().getAsDouble();
            if (step.needsSlot()) free--;
            taken.computeIfAbsent(step.line(), line -> new ArrayList<>()).add(step);
        }
        return merged(taken.values().stream().map(this::joined).toList());
    }

    private List<Step> joined(List<Step> steps) {
        var result = new ArrayList<Step>();
        for (var step : steps) {
            var last = result.isEmpty() ? null : result.getLast();
            if (last != null && last.way() != Way.RECOMB && step.way() != Way.RECOMB) {
                var direct = open(step.line(), last.held(), step.target().id());
                double both = last.coins().orElseThrow() + step.coins().orElseThrow();
                if (direct != null && direct.target().ap() == step.target().ap() && direct.coins().isPresent()
                        && direct.coins().getAsDouble() <= both) {
                    result.set(result.size() - 1, direct);
                    continue;
                }
            }
            result.add(step);
        }
        return result;
    }

    String name(String id) { return ShoppingListBook.name(prices, id); }
}
