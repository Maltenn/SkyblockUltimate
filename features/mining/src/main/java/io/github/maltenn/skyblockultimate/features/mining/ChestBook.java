package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** Timers start at chat discovery, including the short wait for a matching block read. */
final class ChestBook {
    enum State { LOCKED, OPENED, EXPIRED, LOST }
    record Chest(int id, Optional<Vec3> block, long foundAt, boolean guessed, State state, long endedAt) {
        boolean active() {
            return state == State.LOCKED || state == State.LOST;
        }

        double distance(Vec3 player) {
            return block.isPresent() ? player.distanceTo(block.get()) : -1.0;
        }
    }
    record Change(Chest chest, boolean measured) {}
    private record Broken(Vec3 block, long at) {}

    private final ArrayDeque<Broken> breaks = new ArrayDeque<>();
    private final ArrayDeque<Long> durations = new ArrayDeque<>();
    private final List<Chest> entries = new ArrayList<>();
    // Immutable snapshot shared by settling, drawing, alerts and HUD publication.
    // Removing an already ended entry cannot affect it.
    private List<Chest> active;
    private final Set<Integer> pending = new HashSet<>();
    private final Map<Integer, Long> missing = new HashMap<>();
    private final Set<Integer> inferred = new HashSet<>();
    private final List<Change> changes = new ArrayList<>();
    private int serial;

    void broke(Vec3 position, long now) {
        prune(now);
        if (breaks.size() == 64) breaks.removeFirst();
        breaks.addLast(new Broken(position, now));
    }

    /** Whether the player broke this block or one beside it within that time. */
    boolean mined(Vec3 position, long now, long within) {
        for (var broken : breaks.reversed()) {
            if (now - broken.at > within) return false;
            if (broken.block.distanceTo(position) <= 1) return true;
        }
        return false;
    }

    private void prune(long now) {
        while (!breaks.isEmpty() && now - breaks.getFirst().at > 10000) breaks.removeFirst();
    }

    void found(long now) {
        active = null;
        entries.add(new Chest(++serial, Optional.empty(), now, true, State.LOCKED, 0));
        pending.add(serial);
    }

    void scan(List<BlockSeen> chests, Vec3 player, long now) {
        prune(now);
        forgetEnded(now);
        Set<Vec3> free = new LinkedHashSet<>();
        for (var seen : chests) {
            if (seen.holder() == BlockSeen.Holder.PLACED && seen.block().equals("minecraft:chest")) {
                free.add(seen.position());
            }
        }
        // Transitions replace an entry in place and never resize this list.
        for (var chest : entries) {
            if (chest.block.isEmpty()) continue;
            Vec3 position = chest.block.get();
            boolean seen = free.remove(position);
            if (!chest.active()) continue;
            if (seen) {
                missing.remove(chest.id);
                if (chest.state == State.LOST) transition(chest, State.LOCKED, 0, false);
            } else if (chest.state == State.LOCKED && !missing.containsKey(chest.id)) {
                if (player.distanceTo(position) > 11) transition(chest, State.LOST, 0, false);
                else missing.put(chest.id, now);
            }
        }
        if (!pending.isEmpty()) {
            for (var chest : locked()) {
                if (!pending.contains(chest.id) || now - chest.foundAt > 3000) continue;
                Vec3 match = match(free);
                boolean guessed = match == null;
                if (guessed) {
                    var close = free.stream().filter(p -> player.distanceTo(p) <= 6).limit(2).toList();
                    if (close.size() != 1) continue;
                    match = close.getFirst();
                }
                free.remove(match);
                resolve(chest, Optional.of(match), guessed);
            }
        }
        settle(now);
    }

    private Vec3 match(Set<Vec3> free) {
        Vec3 adjacent = null;
        for (var broken : breaks.reversed()) {
            if (free.contains(broken.block)) return broken.block;
            if (adjacent == null) {
                for (var position : free) {
                    if (position.distanceTo(broken.block) <= 1) {
                        adjacent = position;
                        break;
                    }
                }
            }
        }
        return adjacent;
    }

    private Chest resolve(Chest chest, Optional<Vec3> block, boolean guessed) {
        active = null;
        pending.remove(chest.id);
        var resolved = new Chest(chest.id, block, chest.foundAt, guessed, State.LOCKED, 0);
        entries.set(entries.indexOf(chest), resolved);
        changes.add(new Change(resolved, false));
        return resolved;
    }

    private Chest transition(Chest chest, State state, long at, boolean measured) {
        active = null;
        missing.remove(chest.id);
        var next = new Chest(chest.id, chest.block, chest.foundAt, chest.guessed, state, at);
        entries.set(entries.indexOf(chest), next);
        if (state != State.LOCKED) changes.add(new Change(next, measured));
        return next;
    }

    // A failed read is not evidence of a disappearance.
    void unavailable() {
        active = null;
        missing.clear();
        entries.replaceAll(c -> c.active()
                ? new Chest(c.id, Optional.empty(), c.foundAt, true, State.LOCKED, 0) : c);
    }

    private void forgetEnded(long now) {
        entries.removeIf(c -> {
            if (c.active() || now - c.endedAt < 10000) return false;
            inferred.remove(c.id);
            return true;
        });
    }

    private void settle(long now) {
        forgetEnded(now);
        for (var c : locked()) {
            if (pending.contains(c.id) && now - c.foundAt >= 3000) resolve(c, Optional.empty(), true);
            Long gone = missing.get(c.id);
            if (gone == null || now - gone < 3000) continue;
            long age = (gone - c.foundAt) / 1000;
            if (age >= 25) sample(age);
            else inferred.add(c.id);
            transition(c, age >= 25 ? State.EXPIRED : State.OPENED, gone, age >= 25);
        }
    }

    void tick(long now, long lifetime) {
        settle(now);
        for (var c : locked()) {
            if ((c.state == State.LOST || c.block.isEmpty()) && left(c, now, lifetime) == 0) {
                transition(c, State.EXPIRED, now, false);
            }
        }
    }

    Optional<Chest> opened(Vec3 player, long now) {
        forgetEnded(now);
        var choice = locked().stream().filter(c -> missing.containsKey(c.id) && now - missing.get(c.id) <= 3000)
                .max(Comparator.comparingLong(c -> missing.get(c.id)))
                .or(() -> nearest(player).filter(c -> c.distance(player) <= 6))
                .or(() -> locked().stream().max(Comparator.comparingInt(Chest::id)));
        // A delayed header can still supply rewards for a recently inferred opening.
        if (choice.isEmpty()) {
            for (var entry : entries.reversed()) {
                if (inferred.remove(entry.id)) return Optional.of(entry);
            }
        }
        return choice.map(c -> {
            var target = pending.contains(c.id) ? resolve(c, Optional.empty(), true) : c;
            return transition(target, State.OPENED, now, false);
        });
    }

    List<Change> drain() {
        var result = List.copyOf(changes);
        changes.clear();
        return result;
    }

    boolean visible(Chest chest) {
        return chest.state == State.LOCKED && chest.block.isPresent() && !missing.containsKey(chest.id);
    }

    List<Chest> locked() {
        if (active == null) active = entries.stream().filter(Chest::active).toList();
        return active;
    }

    Optional<Chest> nearest(Vec3 player) {
        Chest nearest = null;
        double distance = Double.POSITIVE_INFINITY;
        for (var chest : locked()) {
            if (chest.block.isEmpty()) continue;
            double candidate = chest.distance(player);
            if (nearest == null || Double.compare(candidate, distance) < 0) {
                nearest = chest;
                distance = candidate;
            }
        }
        return Optional.ofNullable(nearest);
    }

    Optional<Chest> soonest(long now) {
        Chest first = null;
        for (var chest : locked()) {
            if (first == null || chest.foundAt < first.foundAt) first = chest;
        }
        return Optional.ofNullable(first);
    }

    static long left(Chest c, long now, long lifetime) {
        return Math.max(0, lifetime - Math.max(0, now - c.foundAt) / 1000);
    }

    boolean learned() {
        return durations.size() >= 3;
    }

    long lifetime(long fallbackSeconds) {
        if (!learned()) return fallbackSeconds;
        var sorted = durations.stream().sorted().toList();
        int mid = sorted.size() / 2;
        return (sorted.get(mid) + sorted.get((sorted.size() - 1) / 2)) / 2;
    }

    private void sample(long seconds) {
        if (durations.size() == 10) durations.removeFirst();
        durations.addLast(seconds);
    }

    String samples() {
        return durations.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    void restore(String label) {
        durations.clear();
        for (String value : label.split(",")) {
            try {
                long seconds = Long.parseLong(value);
                if (seconds >= 25 && seconds <= Long.MAX_VALUE / 1000) sample(seconds);
            } catch (NumberFormatException ignored) {
                // Empty or damaged tracker entry.
            }
        }
    }

    void clear() {
        active = null;
        breaks.clear();
        pending.clear();
        entries.clear();
        changes.clear();
        missing.clear();
        inferred.clear();
    }
}
