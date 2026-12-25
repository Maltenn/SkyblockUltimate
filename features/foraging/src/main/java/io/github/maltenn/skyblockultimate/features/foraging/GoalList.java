package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.ui.EditList;
import java.util.List;
import java.util.Map;

/** The shard goals for the editor ({@code /sbu shard edit}). */
final class GoalList implements EditList {
    private final ShardGoals goals;

    GoalList(ShardGoals goals) { this.goals = goals; }

    @Override public String title() { return "Shard goals"; }
    @Override public String hint() { return "A shard, and how many: max for what its attribute still needs."; }

    @Override public List<Entry> entries() {
        return goals.plan().rows().stream().map(row -> new Entry(row.goal().id(), row.goal().name(), row.count() + " in your box",
                !row.enough(), List.of(amount(row.goal().max() ? "max" : Long.toString(row.goal().target()))))).toList();
    }

    private static Field amount(String value) { return new Field("amount", "How many", Type.LINE, value, "max"); }

    @Override public void set(String id, String field, String value) {
        if (field.equals("amount")) goals.target(id, ShardGoals.amount(value));
    }

    @Override public void remove(String id) { goals.remove(id); }

    @Override public List<Field> blank() {
        return List.of(new Field("shard", "Shard", Type.LINE, "", "Cinderbat"), amount("max"));
    }

    @Override public String add(Map<String, String> values) {
        return goals.add(values.getOrDefault("shard", ""), ShardGoals.amount(values.getOrDefault("amount", "")));
    }
}
