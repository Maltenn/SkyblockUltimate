package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.skyblock.AttributeLevels;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalDouble;
import java.util.function.Function;
import java.util.function.ToLongFunction;

/**
 * Where every goal stands.
 *
 * @param boxRead whether a page of the Hunting Box was ever read, so a count of 0 means none
 */
record GoalPlan(List<Row> rows, boolean boxRead) {
    static final GoalPlan NONE = new GoalPlan(List.of(), false);

    /**
     * @param have in the box as far as known
     * @param need how many the goal asks for, -1 when no menu told yet
     * @param unit what one costs, -1 when that is not known or does not count
     */
    record Row(GoalBook.Goal goal, long have, long need, double unit) {
        boolean known() { return need >= 0; }
        boolean enough() { return known() && have >= need; }
        /** The attribute has its last level. */
        boolean maxed() { return goal.max() && need == 0; }
        long missing() { return known() ? Math.max(0, need - have) : -1; }
        long cost() { return unit > 0 && missing() > 0 ? Math.round(unit * missing()) : -1; }
        String count() { return WoodCard.number(have) + "/" + (known() ? WoodCard.number(need) : "?"); }
        double share() { return !known() ? -1 : need == 0 ? 1 : Math.min(1, (double) have / need); }
    }

    static GoalPlan of(GoalBook book, BoxBook box, ToLongFunction<String> stock, AttributeLevels levels,
                       Function<String, OptionalDouble> price, long now) {
        var rows = new ArrayList<Row>();
        for (var goal : book.goals()) {
            double unit = price.apply(goal.id()).orElse(-1);
            rows.add(new Row(goal, Math.max(0, stock.applyAsLong(goal.id())), GoalBook.need(goal, levels, box).orElse(-1),
                    Double.isFinite(unit) && unit > 0 ? unit : -1));
        }
        // Enough to finish an attribute is something to do now. Shards that only had to be there come last.
        rows.sort(Comparator.comparingInt((Row row) -> row.enough() ? row.goal().max() ? 0 : 2 : 1)
                .thenComparing(Comparator.comparingDouble(Row::share).reversed())
                .thenComparing(row -> row.goal().name(), String.CASE_INSENSITIVE_ORDER));
        return new GoalPlan(List.copyOf(rows), box.coverage(now).read() > 0);
    }

    long open() { return rows.stream().filter(row -> !row.enough()).count(); }
    long missing() { return rows.stream().mapToLong(row -> Math.max(0, row.missing())).sum(); }
    /** For the goals with a price. */
    long cost() { return rows.stream().mapToLong(row -> Math.max(0, row.cost())).sum(); }
    boolean allPriced() { return rows.stream().allMatch(row -> row.enough() || row.cost() > 0); }

    Row row(String id) {
        return rows.stream().filter(row -> row.goal().id().equals(id)).findFirst().orElse(null);
    }
}
