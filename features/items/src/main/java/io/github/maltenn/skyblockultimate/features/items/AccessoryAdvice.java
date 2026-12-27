package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.AccessoryBag.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import java.util.*;

/** One snapshot per bag or market revision. Unknown costs never enter the plan. */
final class AccessoryAdvice {
    static final String RECOMBOBULATOR = "RECOMBOBULATOR_3000";
    enum Kind { MISSING, UPGRADE, HINT_ONLY, RECOMB, DUPLICATE }
    record Position(int page, int slot) {}
    record Candidate(Position position, Kind kind, String target, String label, int gain,
                     OptionalDouble coins, String hint) {
        boolean needsSlot() { return kind == Kind.MISSING; }
        double rate() { return coins.orElse(Double.POSITIVE_INFINITY) / gain; }
    }
    /** What the card lists. */
    enum Filter {
        ALL, NEW, UPGRADES;

        boolean takes(Candidate c) {
            return this == ALL || (this == NEW) == (c.kind() == Kind.MISSING);
        }
    }
    record Plan(int mp, double coins, List<Candidate> steps) {}
    private static final Comparator<Candidate> ORDER = Comparator.comparingDouble(Candidate::rate)
            .thenComparing(Comparator.comparingInt(Candidate::gain).reversed()).thenComparing(Candidate::label);

    final Map<String, Owned> owned = new HashMap<>();
    final List<Candidate> ranked = new ArrayList<>();
    final List<Candidate> duplicates = new ArrayList<>();
    final Map<Position, List<Candidate>> details = new HashMap<>();
    /** Legendary and Mythic ones without an enrichment, on the pages read. */
    final Map<Position, String> plain = new LinkedHashMap<>();
    final boolean npc;
    /** With no slot left a new accessory only fits after an upgrade of the bag, so it comes after what can be done now. */
    final boolean full;
    int missing;
    int upgradable;
    private final Prices prices;
    private final ItemUpgrades items;
    private final long tax;
    private final double claim;
    private final AccessoryChains chains = AccessoryChains.bundled();

    AccessoryAdvice(AccessoryBook book, Prices prices, ItemUpgrades items, boolean recombs, long tax,
                    double claim) {
        this.prices = prices;
        this.items = items;
        this.tax = tax;
        this.claim = claim;
        npc = prices.valuation() == Valuation.NPC;
        full = book.slots.isPresent() && book.slots.get().free() == 0;
        var latest = new HashMap<String, Position>();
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
        for (var page : book.pages.values()) {
            for (var item : page.owned()) {
                var position = new Position(page.page(), item.slot());
                boolean counts = position.equals(latest.get(item.id()));
                if (counts && !item.hint().isEmpty()) upgradable++;
                if (item.plain()) plain.put(position, name(item.id()));
                evaluate(position, item, recombs, counts);
            }
            for (var dye : page.missing()) {
                missing++;
                var pos = new Position(page.page(), dye.slot());
                var choices = new ArrayList<Candidate>();
                String resolved = dye.id().isEmpty() ? prices.idForName(dye.name()).orElse("") : dye.id();
                if (!resolved.isEmpty()) {
                    var family = chains.family(resolved);
                    for (String id : family) {
                        int mp = AccessoryPower.forecast(items, id);
                        if (mp > 0) choices.add(new Candidate(pos, Kind.MISSING, id,
                                id.equals(resolved) ? dye.name() : name(id), mp,
                                cost(null, id, new HashSet<>()), dye.howTo()));
                    }
                    if (!seen.contains(resolved) && Collections.disjoint(owned.keySet(), family)) rank(choices);
                    seen.addAll(family);
                }
                if (choices.isEmpty()) choices.add(new Candidate(pos, Kind.HINT_ONLY, dye.id(), dye.name(),
                        0, OptionalDouble.empty(), dye.howTo()));
                details.put(pos, choices);
            }
        }
        ranked.sort(full ? Comparator.comparing(Candidate::needsSlot).thenComparing(ORDER) : ORDER);
    }

    /** Whether the bag has no room for this one. */
    boolean waits(Candidate c) {
        return full && c.needsSlot();
    }

    /** The best step that can be done now. */
    Optional<Candidate> top() {
        return ranked.stream().findFirst().filter(c -> !waits(c));
    }

    List<Candidate> ranked(Filter filter) {
        return ranked.stream().filter(filter::takes).toList();
    }

    /** The filters that would show something else, for the switch. */
    boolean mixed() {
        return !ranked(Filter.NEW).isEmpty() && !ranked(Filter.UPGRADES).isEmpty();
    }

    /** What to search for: the item itself, or the recombobulator for it. */
    String wanted(Candidate c) {
        return c.kind() == Kind.RECOMB ? name(RECOMBOBULATOR) : name(c.target());
    }

    private void rank(List<Candidate> choices) {
        Candidate best = null;
        for (var c : choices) {
            if (c.gain() > 0 && (best == null || ORDER.compare(c, best) < 0)) best = c;
        }
        if (best != null) ranked.add(best);
    }

    /** A page read earlier can still list an accessory that has moved, and a second copy adds nothing. */
    private static boolean newer(AccessoryBook book, Position position, Owned item, Position other, Owned known) {
        int read = Long.compare(book.times.getOrDefault(position.page(), 0L), book.times.getOrDefault(other.page(), 0L));
        return read > 0 || read == 0 && item.mp() > known.mp();
    }

    private void evaluate(Position pos, Owned item, boolean recombs, boolean counts) {
        String id = item.id();
        var higher = chains.higher(id);
        if (!Collections.disjoint(owned.keySet(), higher)) {
            if (counts) duplicates.add(new Candidate(pos, Kind.DUPLICATE, id, name(id), 0, sell(id), item.hint()));
            return;
        }
        var choices = new ArrayList<Candidate>();
        if (!item.hint().isEmpty()) {
            for (String target : higher) {
                if (item.estimated() && item.mp() <= 0) continue;
                Candidate best = null;
                if (item.recomb()) {
                    // Crafting keeps the recombobulator, buying the higher tier does not.
                    int gain = AccessoryPower.forecastRecombed(items, target) - item.mp();
                    if (gain > 0 && crafted(id, target, new HashSet<>())) best = new Candidate(pos, Kind.UPGRADE,
                            target, name(target), gain, craftOnly(id, target, new HashSet<>()), item.hint());
                }
                int gain = AccessoryPower.forecast(items, target) - item.mp();
                if (gain > 0) {
                    var plain = new Candidate(pos, Kind.UPGRADE, target, name(target), gain,
                            cost(id, target, new HashSet<>()), item.hint());
                    if (best == null || ORDER.compare(plain, best) < 0) best = plain;
                }
                if (best != null) choices.add(best);
            }
            if (choices.isEmpty()) choices.add(new Candidate(pos, Kind.HINT_ONLY, id, name(id), 0,
                    OptionalDouble.empty(), item.hint()));
            details.put(pos, choices);
        }
        if (recombs && !item.recomb()
                && items.facts(id).flatMap(CatalogFacts::recombobulatable).orElse(true)) {
            int gain = item.rarity().map(r -> AccessoryPower.recomb(r, id)).orElse(0);
            if (gain > 0) choices.add(new Candidate(pos, Kind.RECOMB, id, "Recomb " + name(id),
                    gain, buy(RECOMBOBULATOR), item.hint()));
        }
        if (counts) rank(choices);
    }

    private String name(String id) {
        var known = prices.nameForId(id);
        if (known.isPresent()) return known.get();
        var words = new StringJoiner(" ");
        for (String word : id.split("_")) {
            if (!word.isEmpty()) words.add(word.charAt(0) + word.substring(1).toLowerCase(Locale.ROOT));
        }
        return words.toString();
    }

    OptionalDouble buy(String id) {
        if (npc) return OptionalDouble.empty();
        var price = prices.bazaarBuy(id);
        return price.isPresent() ? price : prices.lowestBin(id);
    }

    private OptionalDouble sell(String id) {
        double sale = npc ? 0 : CraftCost.sale(prices, tax, claim, id, 1);
        return sale > 0 ? OptionalDouble.of(sale) : OptionalDouble.empty();
    }

    private OptionalDouble craft(AccessoryChains.Step step) {
        if (step.coins() == 0 && step.inputs().isEmpty()) return OptionalDouble.empty();
        double total = step.coins();
        for (var input : step.inputs().entrySet()) {
            var price = buy(input.getKey());
            if (price.isEmpty()) return OptionalDouble.empty();
            total += price.getAsDouble() * input.getValue();
        }
        return OptionalDouble.of(total);
    }

    /** Whether crafting steps alone lead from one tier to the other. */
    private boolean crafted(String from, String to, Set<String> path) {
        if (!path.add(to)) return false;
        for (String prev : chains.previous(to)) {
            if (chains.step(prev, to).kind().equals("crafting")
                    && (prev.equals(from) || crafted(from, prev, path))) return true;
        }
        return false;
    }

    private OptionalDouble craftOnly(String from, String to, Set<String> path) {
        if (npc || !path.add(to)) return OptionalDouble.empty();
        double best = Double.POSITIVE_INFINITY;
        for (String prev : chains.previous(to)) {
            var step = chains.step(prev, to);
            if (!step.kind().equals("crafting")) continue;
            double before = prev.equals(from) ? 0 : craftOnly(from, prev, path).orElse(Double.POSITIVE_INFINITY);
            best = Math.min(best, before + craft(step).orElse(Double.POSITIVE_INFINITY));
        }
        path.remove(to);
        return Double.isFinite(best) ? OptionalDouble.of(best) : OptionalDouble.empty();
    }

    // Walk backwards to the owned item or a purchasable root, rejecting cycles.
    private OptionalDouble cost(String from, String to, Set<String> path) {
        if (npc || !path.add(to)) return OptionalDouble.empty();
        double best = Double.POSITIVE_INFINITY;
        if (path.size() == 1 || (from == null && chains.previous(to).isEmpty())) {
            var sale = from == null ? OptionalDouble.of(0) : sell(from);
            if (sale.isPresent()) best = Math.max(0, buy(to).orElse(best) - sale.getAsDouble());
        }
        for (String prev : chains.previous(to)) {
            double step = craft(chains.step(prev, to)).orElse(Double.POSITIVE_INFINITY);
            if (step >= best) continue;
            double before = prev.equals(from) ? 0 : cost(from, prev, path).orElse(Double.POSITIVE_INFINITY);
            best = Math.min(best, before + step);
        }
        path.remove(to);
        return Double.isFinite(best) ? OptionalDouble.of(best) : OptionalDouble.empty();
    }

    Optional<Plan> plan(long budget, int free) {
        var steps = new ArrayList<Candidate>();
        double coins = 0;
        int mp = 0;
        for (var c : ranked) {
            if (c.coins().isEmpty() || c.needsSlot() && free <= 0 || coins + c.coins().getAsDouble() > budget) continue;
            steps.add(c);
            coins += c.coins().getAsDouble();
            mp += c.gain();
            if (c.needsSlot()) free--;
        }
        return steps.isEmpty() ? Optional.empty() : Optional.of(new Plan(mp, coins, List.copyOf(steps)));
    }
}
