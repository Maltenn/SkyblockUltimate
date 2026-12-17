package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.BlockChanged;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.dungeons.LividColors.Signal;
import java.util.*;

/** A change can arrive before the first post-blindness mob read. Keep its original time. */
final class LividSignal {
    private record Change(Signal signal, long at) {}
    private final Map<Vec3, Change> pending = new HashMap<>();
    private Vec3 position;
    private Signal colour;
    private long firstAt, changedAt, changes;

    void offer(BlockChanged event, Set<LividColors> seen, long now) {
        if (event == null || event.position() == null) return;
        Vec3 pos = event.position();
        if (position != null && !position.equals(pos)) return;
        var next = LividColors.forBlock(event.to()).orElse(null);
        if (next == null || next.equals(colour)) return;
        if (position == null) {
            expire(now);
            var prior = pending.put(pos, new Change(next, now));
            boolean repeated = pending.size() == 1 && prior != null && !prior.signal.equals(next);
            if (!repeated && Collections.disjoint(next.accepted(), seen)) return;
            if (repeated) lock(pos, prior);
        }
        lock(pos, new Change(next, now));
    }

    void observe(Set<LividColors> seen, long now) {
        if (position != null) return;
        expire(now);
        Map.Entry<Vec3, Change> match = null;
        for (var candidate : pending.entrySet()) {
            if (!Collections.disjoint(candidate.getValue().signal.accepted(), seen)) {
                if (match != null) return;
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

    void reset() {
        pending.clear();
        position = null;
        colour = null;
        changedAt = firstAt = changes = 0;
    }
}
