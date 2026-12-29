package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.WoodCard.number;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.StringJoiner;
import java.util.function.Function;
import java.util.function.ToLongFunction;

/** How the shard of a goal is fused: with shards at hand if there are any to spare, else the recipe in words. */
final class GoalFusion {
    private GoalFusion() {}

    /** @param each what the shards for one of the result cost, -1 without prices */
    private record Way(List<FusionRead.Input> inputs, int makes, double each, boolean listed) {
        List<Element> lines() {
            var text = new StringJoiner(" + ");
            for (var input : inputs) text.add(input.required() + " " + input.icon().name());
            return List.of(Ui.row("Fuse", "makes " + makes + (each > 0 ? " · " + number(Math.round(each)) + " coins each" : "")),
                    Ui.hint(text + (listed ? " · not tried yet" : "")));
        }
    }

    /**
     * Lines for every goal that is still open and can be fused.
     *
     * @param price what buying one costs. Shards without a price come last
     */
    static Map<String, List<Element>> ways(GoalPlan plan, FusionBook book, ToLongFunction<String> stock,
                                           Function<String, OptionalDouble> price) {
        var lines = new HashMap<String, List<Element>>();
        if (plan.rows().stream().allMatch(GoalPlan.Row::enough)) return lines;
        // Shards of another goal are no material until that goal has enough.
        ToLongFunction<String> spare = id -> {
            var goal = plan.row(id);
            long have = Math.max(0, stock.applyAsLong(id));
            return goal == null ? have : goal.known() ? Math.max(0, have - goal.need()) : 0;
        };
        var ways = new HashMap<String, Way>();
        for (var known : FusionList.BUNDLED.possible(shard -> spare.applyAsLong(shard.id()), shard -> FusionList.need(shard, book),
                shard -> price.apply(shard.id()).orElse(1e12))) {
            if (plan.row(known.result().id()) == null) continue;
            var inputs = FusionList.inputs(known, book);
            boolean listed = book.recipe(inputs, known.result().name()).isEmpty();
            ways.put(known.result().id(), new Way(inputs, known.makes(), each(inputs, known.makes(), price), listed));
        }
        // What the player did is certain, so it goes first.
        for (var recipe : book.recipes()) {
            String id = ShardIds.productId(recipe.output());
            if (plan.row(id) == null || recipe.inputs().stream().anyMatch(i -> spare.applyAsLong(i.icon().id()) < i.required())) continue;
            int makes = Math.max(1, recipe.count());
            var way = new Way(recipe.inputs(), makes, each(recipe.inputs(), makes, price), false);
            var before = ways.get(id);
            if (before == null || before.listed() || way.each() < before.each()) ways.put(id, way);
        }
        for (var row : plan.rows()) {
            if (row.enough()) continue;
            String id = row.goal().id();
            if (ways.containsKey(id)) lines.put(id, ways.get(id).lines());
            else FusionList.BUNDLED.words(id).ifPresent(words -> lines.put(id, List.of(Ui.hint("Fuse " + words))));
        }
        return lines;
    }

    private static double each(List<FusionRead.Input> inputs, int makes, Function<String, OptionalDouble> price) {
        double sum = 0;
        for (var input : inputs) {
            double unit = price.apply(input.icon().id()).orElse(-1);
            if (unit <= 0) return -1;
            sum += unit * input.required();
        }
        return sum / makes;
    }
}
