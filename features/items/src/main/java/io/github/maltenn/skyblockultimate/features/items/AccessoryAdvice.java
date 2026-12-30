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

    final Map<String, Owned> owned;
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
    final AccessorySteps steps;
    private final Prices prices;
    private final ItemUpgrades items;
    private final long tax;
    private final double claim;
    private final AccessoryChains chains = AccessoryChains.bundled();

    AccessoryAdvice(AccessoryBook book, AccessorySteps steps, Prices prices, ItemUpgrades items, long tax, double claim) {
        this.steps = steps;
        this.prices = prices;
        this.items = items;
        this.tax = tax;
        this.claim = claim;
        npc = prices.valuation() == Valuation.NPC;
        full = book.slots.isPresent() && book.slots.get().free() == 0;
        owned = steps.owned;
        var lines = new HashMap<Position, AccessorySteps.Line>();
        for (var line : steps.lines) {
            lines.put(line.position(), line);
            var first = line.steps().isEmpty() ? line.next() : line.steps().getFirst();
            if (first != null && first.gain() > 0) ranked.add(candidate(first));
        }
        for (var page : book.pages.values()) {
            for (var item : page.owned()) {
                var position = new Position(page.page(), item.slot());
                boolean counts = position.equals(steps.latest.get(item.id()));
                if (counts && !item.hint().isEmpty()) upgradable++;
                if (item.plain()) plain.put(position, steps.name(item.id()));
                if (!Collections.disjoint(owned.keySet(), chains.higher(item.id()))) {
                    if (counts) duplicates.add(new Candidate(position, Kind.DUPLICATE, item.id(), steps.name(item.id()), 0,
                            sell(item.id()), item.hint()));
                } else if (!item.hint().isEmpty()) {
                    details.put(position, choices(position, new AccessorySteps.Held(item.id(), item.recomb(), item.mp()),
                            lines.getOrDefault(steps.latest.get(item.id()), null), steps.name(item.id()), item.hint(),
                            item.estimated() && item.mp() <= 0 ? Set.of() : chains.higher(item.id())));
                }
            }
            for (var dye : page.missing()) {
                missing++;
                var position = new Position(page.page(), dye.slot());
                String id = steps.id(dye);
                details.put(position, choices(position, null, lines.get(position), dye.name(), dye.howTo(),
                        id.isEmpty() ? Set.of() : chains.family(id)));
            }
        }
        ranked.sort(full ? Comparator.comparing(Candidate::needsSlot).thenComparing(ORDER) : ORDER);
    }

    /** What the card beside the menu says about one slot: each tier with its price, and the bag's own words. */
    private List<Candidate> choices(Position position, AccessorySteps.Held held, AccessorySteps.Line line, String name,
                                    String hint, Set<String> targets) {
        var choices = new ArrayList<Candidate>();
        for (String target : targets) {
            var step = steps.open(line, held, target);
            int gain = step != null ? step.gain() : AccessoryPower.forecast(items, target) - (held == null ? 0 : held.ap());
            if (gain > 0) choices.add(new Candidate(position, held == null ? Kind.MISSING : Kind.UPGRADE, target,
                    steps.name(target), gain, step == null ? OptionalDouble.empty() : step.coins(), hint));
        }
        if (choices.isEmpty()) choices.add(new Candidate(position, Kind.HINT_ONLY, "", name, 0, OptionalDouble.empty(), hint));
        return choices;
    }

    private Candidate candidate(AccessorySteps.Step step) {
        // A price behind a collection is not one to spend yet.
        OptionalDouble coins = step.open() ? step.coins() : OptionalDouble.empty();
        boolean recomb = step.way() == AccessorySteps.Way.RECOMB;
        String name = steps.name(step.target().id());
        return new Candidate(step.line().position(), recomb ? Kind.RECOMB : step.held() == null ? Kind.MISSING : Kind.UPGRADE,
                step.target().id(), recomb ? "Recomb " + name : name, step.gain(), coins, step.line().hint());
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
        return c.kind() == Kind.RECOMB ? steps.name(RECOMBOBULATOR) : steps.name(c.target());
    }

    private OptionalDouble sell(String id) {
        double sale = npc ? 0 : CraftCost.sale(prices, tax, claim, id, 1);
        return sale > 0 ? OptionalDouble.of(sale) : OptionalDouble.empty();
    }

    /** The price of a ready made one, empty when nobody sells it. */
    OptionalDouble buy(String id) {
        return AccessorySteps.coins(steps.routes.offer(id).map(AccessoryRoutes.Offer::coins).orElse(-1.0));
    }

    Optional<Plan> plan(long budget, int free) {
        var affordable = steps.within(budget, free);
        double coins = 0;
        int mp = 0;
        for (var step : affordable) {
            coins += step.coins().orElse(0);
            mp += step.gain();
        }
        return affordable.isEmpty() ? Optional.empty()
                : Optional.of(new Plan(mp, coins, affordable.stream().map(this::candidate).toList()));
    }
}
