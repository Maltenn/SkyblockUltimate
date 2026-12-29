package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.util.*;
import java.util.function.Function;

/** Snapshot for a menu update. The Hunting Box belongs to its own tracker. */
final class FusionPlan {
    /** @param hunting the Hunting level it still needs before it can be syphoned, 0 when nothing is in the way */
    record Stock(FusionRead.Icon icon, OptionalLong owned, Optional<BoxShard> attribute,
                 Optional<Boolean> fresh, OptionalLong unit, String age, int hunting) {
        Optional<Boolean> ready() {
            return attribute.filter(s -> s.maxed() || s.need().isPresent())
                    .map(s -> hunting == 0 && s.ready(owned.orElseThrow() + 1));
        }
    }
    record Value(OptionalLong used, OptionalLong made, String missing) {
        OptionalLong profit() {
            return used.isPresent() && made.isPresent()
                    ? OptionalLong.of(made.getAsLong() - used.getAsLong()) : OptionalLong.empty();
        }
    }
    record Ingredient(Stock stock, long required) {
        OptionalLong repeats() {
            return stock.owned.isEmpty() || required == 0 ? OptionalLong.empty()
                    : OptionalLong.of(stock.owned.getAsLong() / required);
        }
    }
    /**
     * @param makes shards one fusion gives, or 0 when the player never did this fusion
     * @param listed from the list that comes with the mod: the player never did it, so nobody saw it in this game
     */
    record Preview(List<Ingredient> inputs, Optional<Stock> output, Value value, OptionalLong repeats, int makes,
                   boolean listed) {
        int gain() { return Math.max(1, makes); }

        OptionalLong all() {
            return repeats.isPresent() && value.profit().isPresent()
                    ? OptionalLong.of(repeats.getAsLong() * value.profit().getAsLong()) : OptionalLong.empty();
        }
    }

    private final FusionBook book;
    private final Map<String, BoxBook.Row> rows;
    private final Function<String, OptionalDouble> price;
    private final BoxBook.Rules level;
    private final boolean complete;
    private final String age;
    private final SaleFees fees;
    private final FusionList list;
    final boolean noMarket;
    final boolean noBox;

    FusionPlan(FusionBook book, BoxBook box, long now, long staleHours, Prices prices, String source) {
        this(book, box, rows(box), now, staleHours, prices, source, -1, SaleFees.NONE, null);
    }

    /**
     * @param rows {@link #rows(BoxBook)} of this box, kept while the box is the same
     * @param hunting the player's Hunting level, or -1 while it is not known
     * @param fees what a sale costs, for the choice which fusion is worth it
     * @param list fusions the player did not do yet, or null to leave them out
     */
    FusionPlan(FusionBook book, BoxBook box, Map<String, BoxBook.Row> rows, long now, long staleHours, Prices prices,
               String source, long hunting, SaleFees fees, FusionList list) {
        this.book = book;
        this.fees = fees;
        this.list = list;
        level = new BoxBook.Rules(0, Set.of(), false, true, hunting);
        this.rows = rows;
        var coverage = box.coverage(now);
        complete = coverage.complete();
        noBox = coverage.pages() == 0;
        age = coverage.minutes() >= staleHours * 60 ? "Hunting Box read " + coverage.minutes() / 60 + "h ago" : "";
        noMarket = prices.valuation() == Valuation.NPC;
        price = noMarket || source.equals("none") ? id -> OptionalDouble.empty()
                : source.equals("sell_order") ? prices::bazaarBuy : prices::bazaarSell;
        pricing = !noMarket && !source.equals("none");
    }

    final boolean pricing;

    static Map<String, BoxBook.Row> rows(BoxBook box) {
        var rows = new HashMap<String, BoxBook.Row>();
        box.totals(id -> OptionalDouble.empty(), new BoxBook.Rules(0, "", false, true, -1))
                .rows().forEach(row -> rows.put(row.shard().id(), row));
        return rows;
    }

    /** The page's own icon of a shard. A page is short, and only a few fusions are known. */
    private static FusionRead.Icon onPage(List<FusionRead.Icon> icons, FusionRead.Icon shard) {
        for (var icon : icons) if (icon.name().equals(shard.name())) return icon;
        return shard;
    }

    /** From the saved box, or -1 when it does not know this shard. */
    private long stored(String id) {
        var row = rows.get(id);
        return row == null ? -1 : Math.max(0, row.amount() + book.delta(id));
    }

    Stock stock(FusionRead.Icon icon, boolean fresh) {
        String id = icon.id();
        var row = Optional.ofNullable(rows.get(id));
        var owned = icon.owned();
        if (owned.isEmpty() && row.isPresent()) {
            owned = OptionalLong.of(Math.max(0, row.get().amount() + book.delta(id)));
        }
        var unit = price.apply(id);
        return new Stock(icon, owned, row.map(BoxBook.Row::shard).filter(s -> !s.locked()),
                fresh || complete || row.isPresent() ? Optional.of(fresh || row.isEmpty()) : Optional.empty(),
                unit.isPresent() ? OptionalLong.of(Math.round(unit.getAsDouble())) : OptionalLong.empty(),
                row.isPresent() && icon.owned().isEmpty() ? age : "", level.needs(id));
    }

    Value value(List<FusionRead.Input> inputs, Optional<String> output, int count) {
        var missing = new StringJoiner(", ");
        double sum = 0;
        for (var input : inputs) {
            var unit = price.apply(input.icon().id());
            if (unit.isEmpty()) missing.add(input.icon().name());
            else sum += unit.getAsDouble() * input.required();
        }
        var used = missing.length() == 0 && !inputs.isEmpty() ? OptionalLong.of(Math.round(sum)) : OptionalLong.empty();
        var made = OptionalLong.empty();
        if (output.isPresent()) {
            var unit = price.apply(ShardIds.productId(output.get()));
            if (unit.isPresent()) made = OptionalLong.of(Math.round(unit.getAsDouble() * count));
            else missing.add(output.get());
        }
        return new Value(used, made, pricing ? missing.toString() : "");
    }

    Ingredient ingredient(FusionRead.Icon icon) {
        return new Ingredient(stock(icon, false), book.required(icon.id()));
    }

    OptionalLong setValue(Ingredient input) {
        var unit = price.apply(input.stock.icon.id());
        return unit.isEmpty() ? OptionalLong.empty() : OptionalLong.of(Math.round(unit.getAsDouble() * input.required));
    }

    Preview preview(FusionRead.Plan plan) {
        return preview(plan, plan.output().flatMap(o -> book.recipe(plan.inputs(), o.name()))
                .map(FusionBook.Recipe::count).orElse(0), false);
    }

    private Preview preview(FusionRead.Plan plan, int makes, boolean listed) {
        var inputs = new ArrayList<Ingredient>(plan.inputs().size());
        long least = Long.MAX_VALUE;
        boolean known = true;
        for (var i : plan.inputs()) {
            var input = new Ingredient(stock(i.icon(), false), i.required());
            inputs.add(input);
            var times = input.repeats();
            if (times.isEmpty()) known = false;
            else least = Math.min(least, times.getAsLong());
        }
        var output = plan.output().map(o -> stock(new FusionRead.Icon(-1, o.name(), OptionalLong.empty()), o.fresh()));
        var repeats = !known || inputs.isEmpty() ? OptionalLong.empty() : OptionalLong.of(least);
        var name = plan.output().map(FusionRead.Output::name);
        return new Preview(inputs, output, value(plan.inputs(), name, Math.max(1, makes)), repeats, makes, listed);
    }

    /** What is left of both sides after the tax: the shards could be sold instead of fused. */
    private Preview afterTax(Preview p) {
        var value = p.value();
        return new Preview(p.inputs(), p.output(), new Value(afterTax(value.used()), afterTax(value.made()), value.missing()),
                p.repeats(), p.makes(), p.listed());
    }

    private OptionalLong afterTax(OptionalLong coins) {
        return coins.isEmpty() ? coins : OptionalLong.of(Math.round(fees.afterBazaar(coins.getAsLong())));
    }

    private boolean worthIt(Preview p) {
        return p.repeats().orElse(0) > 0 && (pricing ? p.value().profit().orElse(0) > 0
                : p.output().flatMap(Stock::attribute).filter(BoxShard::maxed).isEmpty());
    }

    /**
     * Fusions the player never did, the cheapest way to each result. One the player did wins over the list. Without a
     * market only shards of finished attributes are used: the others are still to be syphoned.
     */
    private void listed(List<FusionRead.Icon> icons, List<Preview> found) {
        var own = new HashSet<String>();
        for (var p : found) own.add(p.output().orElseThrow().icon().id());
        var open = new HashMap<String, FusionRead.Icon>();
        for (var icon : icons) open.put(icon.id(), icon);
        var ways = list.possible(shard -> {
            var row = rows.get(shard.id());
            if (!pricing && (row == null || !row.shard().maxed())) return 0;
            var icon = open.get(shard.id());
            return icon != null && icon.owned().isPresent() ? icon.owned().getAsLong() : stored(shard.id());
        }, shard -> FusionList.need(shard, book), shard -> pricing ? price.apply(shard.id()).orElse(Double.NaN) : 1);
        for (var way : ways) {
            if (own.contains(way.result().id())) continue;
            var inputs = FusionList.inputs(way, book);
            if (book.recipe(inputs, way.result().name()).isPresent()) continue;
            var preview = afterTax(preview(new FusionRead.Plan(inputs.stream().map(i ->
                    new FusionRead.Input(open.getOrDefault(i.icon().id(), i.icon()), i.required())).toList(),
                    Optional.of(new FusionRead.Output(way.result().name(), false))), way.makes(), true));
            if (worthIt(preview)) found.add(preview);
        }
    }

    /**
     * Known fusions the stock allows now, best first: by what all repeats earn, or without a market by whether the
     * result still has a level to gain. A fusion that loses coins after the Bazaar tax is not worth a line.
     *
     * @param icons shards on the open page, whose own counts win over the saved box
     */
    List<Preview> again(List<FusionRead.Icon> icons) {
        var found = new ArrayList<Preview>();
        for (var recipe : book.recipes()) {
            var inputs = new ArrayList<FusionRead.Input>(2);
            for (var i : recipe.inputs()) {
                var icon = onPage(icons, i.icon());
                long owned = icon.owned().orElseGet(() -> stored(i.icon().id()));
                if (owned >= i.required()) inputs.add(new FusionRead.Input(icon, i.required()));
            }
            if (inputs.size() < recipe.inputs().size()) continue;
            var preview = afterTax(preview(new FusionRead.Plan(inputs, Optional.of(new FusionRead.Output(recipe.output(), false)))));
            if (worthIt(preview)) found.add(preview);
        }
        if (list != null) listed(icons, found);
        found.sort(Comparator.comparingLong((Preview p) -> pricing ? p.all().orElse(0) : p.repeats().orElse(0)).reversed()
                .thenComparing(p -> p.output().orElseThrow().icon().name()));
        return found;
    }
}
