package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.skyblock.AttributeLevels;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.StringJoiner;
import java.util.TreeMap;
import java.util.function.Function;

/** The shards one profile works towards, and what came and went since the Hunting Box was read. */
final class GoalBook {
    static final int MOST = 60;
    static final long MOST_SHARDS = 100_000;
    private static final int CHANGES = 1_000;

    /**
     * @param target how many to have in the box, 0 for what the attribute needs to its maximum
     * @param told whether the player knows that there are enough
     */
    record Goal(String id, String name, long target, boolean told) {
        boolean max() { return target == 0; }
    }

    /** @param carried how many of them came into the inventory and wait there for the box */
    private record Change(long count, long at, long carried) {}

    private final Map<String, Goal> goals = new LinkedHashMap<>();
    private final Map<String, Change> changes = new TreeMap<>();

    Collection<Goal> goals() { return goals.values(); }
    Optional<Goal> goal(String id) { return Optional.ofNullable(goals.get(id)); }
    boolean full() { return goals.size() >= MOST; }

    /** A changed target is news again once it is reached. */
    void put(String id, String name, long target) { goals.put(id, new Goal(id, name, target, false)); }
    void remove(String id) { goals.remove(id); }
    void clear() { goals.clear(); }
    void tell(String id, boolean told) { goals.computeIfPresent(id, (same, g) -> new Goal(id, g.name(), g.target(), told)); }

    /** Shards that went to the box, or out of it by a syphon. */
    void change(String id, long count, long now) {
        var old = changes.get(id);
        if (old == null && changes.size() >= CHANGES) return;
        put(id, old == null ? new Change(count, now, 0) : new Change(old.count + count, now, old.carried));
    }

    /** These catches lie in the inventory: the box counts them once more when they are sent there. */
    void carried(String id, long count) {
        var old = changes.get(id);
        if (old != null) put(id, new Change(old.count, old.at, old.carried + count));
    }

    /** The box counts these from now on. Shards that were no catch, such as bought ones, are new. */
    void sent(String id, long count) {
        var old = changes.get(id);
        if (old == null) return;
        long known = Math.min(count, old.carried);
        put(id, new Change(old.count - known, old.at, old.carried - known));
    }

    private void put(String id, Change change) {
        if (change.count == 0 && change.carried == 0) changes.remove(id);
        else changes.put(id, change);
    }

    long change(String id) {
        var change = changes.get(id);
        return change == null ? 0 : change.count;
    }

    /**
     * What this page of the box shows is counted there. A shard the box never showed may lie on a page still to be read.
     *
     * @param page the page just read
     */
    void boxRead(BoxBook box, Object page) {
        changes.entrySet().removeIf(entry -> box.shard(entry.getKey()).isPresent() ? !box.elsewhere(entry.getKey(), page)
                : box.readSince(entry.getValue().at));
    }

    /** How many a goal is about, 0 when the attribute is maxed. Empty until a menu told. */
    static OptionalLong need(Goal goal, AttributeLevels levels, BoxBook box) {
        if (!goal.max()) return OptionalLong.of(goal.target());
        var level = levels == null ? null : levels.byShard().get(goal.id());
        if (level != null && level.toMax() >= 0) return OptionalLong.of(level.toMax());
        var known = box.shard(goal.id()).map(BoxShard::toMax);
        return known.isPresent() && known.get().isPresent() ? OptionalLong.of(known.get().getAsInt()) : OptionalLong.empty();
    }

    Map<String, String> encode() {
        var labels = new HashMap<String, String>();
        var lines = new StringJoiner("\n");
        for (var g : goals.values()) lines.add(g.id() + "|" + g.name() + "|" + g.target() + "|" + (g.told() ? 1 : 0));
        labels.put("goals", lines.toString());
        var delta = new StringJoiner("\n");
        changes.forEach((id, c) -> delta.add(id + "|" + c.count + "|" + c.at + "|" + c.carried));
        labels.put("changes", delta.toString());
        return labels;
    }

    /** A damaged line is left out, the others stay. */
    static GoalBook decode(Function<String, Optional<String>> label) {
        var book = new GoalBook();
        label.apply("goals").orElse("").lines().limit(MOST).forEach(line -> {
            String[] f = line.split("\\|", -1);
            if (f.length != 4 || f[1].isBlank() || !f[0].equals(ShardIds.productId(f[1]))) return;
            SavedNumbers.whole(f[2]).filter(n -> n >= 0 && n <= MOST_SHARDS)
                    .ifPresent(n -> book.goals.put(f[0], new Goal(f[0], f[1], n, f[3].equals("1"))));
        });
        label.apply("changes").orElse("").lines().limit(CHANGES).forEach(line -> {
            String[] f = line.split("\\|", -1);
            if (f.length != 4 || !f[0].startsWith("SHARD_")) return;
            var count = SavedNumbers.whole(f[1]);
            var at = SavedNumbers.whole(f[2]);
            var carried = SavedNumbers.whole(f[3]).filter(n -> n >= 0);
            if (count.isPresent() && at.isPresent() && carried.isPresent()) {
                book.changes.put(f[0], new Change(count.get(), at.get(), carried.get()));
            }
        });
        return book;
    }
}
