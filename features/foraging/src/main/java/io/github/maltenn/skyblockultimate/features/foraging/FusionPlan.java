package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.util.*;
import java.util.function.Function;

/** Snapshot for a menu update. The Hunting Box belongs to its own tracker. */
final class FusionPlan {
    record Stock(FusionRead.Icon icon, OptionalLong owned, Optional<BoxShard> attribute,
                 Optional<Boolean> fresh, OptionalLong unit, String age) {
        Optional<Boolean> ready() {
            return attribute.filter(s -> s.maxed() || s.need().isPresent())
                    .map(s -> s.ready(owned.orElseThrow() + 1));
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
    record Preview(List<Ingredient> inputs, Optional<Stock> output, Value value, OptionalLong repeats) {
        OptionalLong all() {
            return repeats.isPresent() && value.profit().isPresent()
                    ? OptionalLong.of(repeats.getAsLong() * value.profit().getAsLong()) : OptionalLong.empty();
        }
    }

    private final FusionBook book;
    private final Map<String, BoxBook.Row> rows;
    private final Function<String, OptionalDouble> price;
    private final boolean complete;
    private final String age;
    final boolean noMarket;
    final boolean noBox;

    FusionPlan(FusionBook book, BoxBook box, long now, long staleHours, Prices prices, String source) {
        this(book, box, rows(box), now, staleHours, prices, source);
    }

    /** @param rows {@link #rows(BoxBook)} of this box, kept while the box is the same */
    FusionPlan(FusionBook book, BoxBook box, Map<String, BoxBook.Row> rows, long now, long staleHours, Prices prices,
               String source) {
        this.book = book;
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
        box.totals(id -> OptionalDouble.empty(), new BoxBook.Rules(0, "", false, true))
                .rows().forEach(row -> rows.put(row.shard().id(), row));
        return rows;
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
                row.isPresent() && icon.owned().isEmpty() ? age : "");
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
        var inputs = plan.inputs().stream().map(i -> new Ingredient(stock(i.icon(), false), i.required())).toList();
        var output = plan.output().map(o -> stock(new FusionRead.Icon(-1, o.name(), OptionalLong.empty()), o.fresh()));
        var repeats = inputs.stream().anyMatch(i -> i.repeats().isEmpty()) ? OptionalLong.empty()
                : inputs.stream().mapToLong(i -> i.repeats().orElseThrow()).min();
        return new Preview(inputs, output, value(plan.inputs(), plan.output().map(FusionRead.Output::name), 1), repeats);
    }
}
