package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.BlockArea;
import io.github.maltenn.skyblockultimate.api.world.BlockChanged;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.dungeons.LividColors.Signal;
import java.util.*;

/** A change can arrive before the first post-blindness mob read. Keep its original time. */
final class LividSignal {
    private record Change(Signal signal, long at) {}
    /**
     * Wool in the ceiling of Livid's room. Any other block may have changed for a reason of its own.
     * Source: Odin LividSolver.kt, SkyHanni DungeonLividFinder.kt, Skyblocker LividColor.java.
     */
    static final Set<Vec3> CEILING = Set.of(new Vec3(5, 108, 43), new Vec3(6, 109, 43), new Vec3(5, 110, 42));
    private final Map<Vec3, Change> pending = new HashMap<>();
    private Vec3 position;
    private Signal colour;
    private long firstAt, changedAt, changes, proven;

    void offer(BlockChanged event, Set<LividColors> seen, long now) {
        if (event == null || event.position() == null) return;
        Vec3 pos = event.position();
        boolean ceiling = CEILING.contains(pos);
        if (position != null && !position.equals(pos) && (!ceiling || proven > 0)) return;
        var next = LividColors.forBlock(event.to()).orElse(null);
        if (next == null) return;
        if (next.equals(colour)) {
            if (ceiling && proven == 0) {
                position = pos;
                proven = 1;
            }
            return;
        }
        if (position == null) {
            expire(now);
            var prior = pending.put(pos, new Change(next, now));
            if (!ceiling && pending.keySet().stream().anyMatch(CEILING::contains)) return;
            boolean repeated = pending.size() == 1 && prior != null && !prior.signal.equals(next);
            if (!repeated && Collections.disjoint(next.accepted(), seen)) return;
            if (repeated) lock(pos, prior);
        }
        lock(pos, new Change(next, now));
    }

    /**
     * The ceiling as it hangs there now. It starts red, so for a red Livid nothing ever changes.
     *
     * @return whether this gave a colour that was not known yet
     */
    boolean read(List<BlockArea> areas, long now) {
        // A read can be a moment older than the last change.
        if (colour != null && now - changedAt < 500) return false;
        var votes = new HashMap<Signal, Integer>();
        Vec3 at = null;
        for (var area : areas) {
            if (!CEILING.contains(area.min()) || area.ids().size() != 1) continue;
            var found = LividColors.forBlock(area.ids().getFirst()).orElse(null);
            if (found == null) continue;
            votes.merge(found, 1, Integer::sum);
            at = area.min();
        }
        int most = votes.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        votes.values().removeIf(count -> count < most);
        if (votes.size() != 1) return false;
        var found = votes.keySet().iterator().next();
        if (found.equals(colour)) {
            if (proven > 0) return false;
            proven = 1;
            position = at;
            return true;
        }
        lock(at, new Change(found, now));
        return true;
    }

    void observe(Set<LividColors> seen, long now) {
        if (position != null) return;
        expire(now);
        boolean ceiling = pending.keySet().stream().anyMatch(CEILING::contains);
        Map.Entry<Vec3, Change> match = null;
        for (var candidate : pending.entrySet()) {
            if (ceiling && !CEILING.contains(candidate.getKey())) continue;
            if (!Collections.disjoint(candidate.getValue().signal.accepted(), seen)) {
                if (match != null && !match.getValue().signal.equals(candidate.getValue().signal)) return;
                match = candidate;
            }
        }
        if (match != null) lock(match.getKey(), match.getValue());
    }

    private void expire(long now) {
        pending.values().removeIf(c -> now - c.at > 5000);
    }

    private void lock(Vec3 pos, Change change) {
        if (changes++ == 0) firstAt = change.at;
        if (CEILING.contains(pos)) proven++;
        position = pos;
        colour = change.signal;
        changedAt = change.at;
        pending.clear();
    }

    // A single provisional dye may guide span edits, never body selection.
    Signal provisional() {
        return pending.size() == 1 ? pending.values().iterator().next().signal : null;
    }

    Signal colour() { return colour; }
    Vec3 position() { return position; }
    long changedAt() { return changedAt; }
    long firstAt() { return firstAt; }
    long changes() { return changes; }
    /** Colours read from the ceiling itself. Zero while the colour comes from a block we do not know. */
    long proven() { return proven; }

    void reset() {
        pending.clear();
        position = null;
        colour = null;
        changedAt = firstAt = changes = proven = 0;
    }
}
