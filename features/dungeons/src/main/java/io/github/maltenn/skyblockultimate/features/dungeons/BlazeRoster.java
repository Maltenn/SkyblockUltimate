package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.BlazeDirection.Direction;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/** One column. Losing sight of a member hides its marks without advancing the order. */
final class BlazeRoster {
    /**
     * The mob name the domain reads from the tag "[Lv15]  Blaze 1,234/5,678❤".
     * Source: Skyblocker DungeonBlaze.java, Odin BlazeSolver.kt; OBSERVED
     */
    static final TextPattern NAME = TextPattern.of("mob.dungeon.puzzle_blaze", "^Blaze$", "Blaze");
    record Entry(int id, long key, Vec3 lastSeen, Optional<Box> box, boolean visible) {}

    private final Map<Integer, Entry> remaining = new LinkedHashMap<>();
    private final List<Entry> killed = new ArrayList<>();
    private int total;
    private int unreadable;
    private Vec3 center;

    int total() { return total; }
    int unreadable() { return unreadable; }
    int left() { return remaining.size(); }
    int kills() { return killed.size(); }
    Entry get(int id) { return remaining.get(id); }

    void kill(int id) {
        killed.add(remaining.remove(id));
    }

    List<Entry> ordered(Direction direction) {
        Comparator<Entry> order = Comparator.comparingLong(Entry::key);
        if (direction == Direction.HIGHEST_FIRST) order = order.reversed();
        return remaining.values().stream().sorted(order.thenComparingInt(Entry::id)).toList();
    }

    boolean tie() {
        return remaining.values().stream().mapToLong(Entry::key).distinct().count() < left();
    }

    /** Return nearby disappearances only when the rest of the column is still in view. */
    Optional<Integer> read(List<Mob> mobs, Pattern name, boolean listed, Optional<Vec3> player) {
        unreadable = 0;
        var candidates = new ArrayList<Entry>();
        var present = new HashSet<Integer>();
        var match = name.matcher("");
        for (Mob mob : mobs) {
            if (remaining.containsKey(mob.id())) present.add(mob.id());
            if (!match.reset(mob.name()).matches() || killed.stream().anyMatch(e -> e.id == mob.id())) continue;
            if (mob.maxHealth().isEmpty() && mob.health().isEmpty()) {
                unreadable++;
                continue;
            }
            if (center == null || near(center, mob.position())) {
                long key = mob.maxHealth().isPresent() ? mob.maxHealth().getAsLong() : mob.health().orElseThrow();
                candidates.add(new Entry(mob.id(), key, mob.position(), mob.box(), true));
            }
        }
        List<Entry> group = largest(candidates);
        if (center == null && group.size() < (listed ? 1 : 3)) return Optional.empty();
        if (center == null) center = centroid(group);
        total = Math.max(total, group.size());
        var missing = remaining.values().stream().filter(e -> !present.contains(e.id)).toList();
        remaining.replaceAll((id, e) -> new Entry(id, e.key, e.lastSeen, Optional.empty(), false));
        for (Entry e : group) remaining.put(e.id, e);
        if (missing.size() == 1 && left() > 1 && group.size() == left() - 1) {
            Entry lost = missing.getFirst();
            if (lost.visible && player.filter(p -> p.distanceTo(lost.lastSeen) <= 16).isPresent()) {
                return Optional.of(lost.id);
            }
        }
        return Optional.empty();
    }

    static boolean near(Vec3 a, Vec3 b) {
        return Math.hypot(a.x() - b.x(), a.z() - b.z()) <= 20;
    }

    static Vec3 centroid(List<Entry> group) {
        double x = 0;
        double z = 0;
        for (Entry e : group) {
            x += e.lastSeen.x();
            z += e.lastSeen.z();
        }
        return new Vec3(x / group.size(), 0, z / group.size());
    }

    // Try each neighbourhood, peeling off outliers until every member fits the mean.
    private static List<Entry> largest(List<Entry> candidates) {
        List<Entry> best = List.of();
        for (Entry seed : candidates) {
            var group = new ArrayList<>(candidates);
            group.removeIf(e -> Math.hypot(e.lastSeen.x() - seed.lastSeen.x(),
                    e.lastSeen.z() - seed.lastSeen.z()) > 40);
            while (group.size() > best.size()) {
                Vec3 mean = centroid(group);
                Entry far = group.stream().max(Comparator.comparingDouble(e ->
                        Math.hypot(e.lastSeen.x() - mean.x(), e.lastSeen.z() - mean.z()))).orElseThrow();
                if (near(mean, far.lastSeen)) {
                    best = group;
                    break;
                }
                group.remove(far);
            }
            if (best.size() == candidates.size()) break;
        }
        return best;
    }
}
