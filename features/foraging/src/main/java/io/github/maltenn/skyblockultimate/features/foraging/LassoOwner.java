package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.LeashEnd;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntFunction;

/**
 * Which fresh bar hangs at the end of the player's own leash. Skyblocker LassoHud.java pairs the
 * bar with the leashed entity within the same four blocks. Without a visible leash nothing is decided.
 */
final class LassoOwner {
    private static final double REACH = 4;
    private static final long KEEP = 3000;
    /** A bar with no known place is left to the timing rules after this long. */
    private static final long UNPLACED = 500;

    /** A bar as first and last seen. {@code held}: withheld from the run until its place is known. */
    record Candidate(LassoBar first, LassoBar last, long at, boolean held) {}

    private final Map<Integer, Candidate> candidates = new LinkedHashMap<>();
    private final Set<Integer> foreign = new HashSet<>();

    boolean foreign(int id) {
        return foreign.contains(id);
    }

    /** True while this bar waits for the next read. */
    boolean offer(LassoBar bar, boolean fresh, boolean leashed, long now) {
        int id = bar.entityId();
        var known = candidates.get(id);
        if (known != null) {
            candidates.put(id, new Candidate(known.first, bar, known.at, known.held));
            return known.held;
        }
        if (!fresh) return false;
        candidates.values().removeIf(old -> now - old.at > KEEP);
        candidates.put(id, new Candidate(bar, bar, now, leashed));
        return leashed;
    }

    /** The bar closest to a leash end, once; the others are someone else's. */
    Optional<Candidate> own(List<LeashEnd> ends, IntFunction<Optional<Vec3>> place) {
        if (ends.isEmpty() || candidates.isEmpty()) return Optional.empty();
        Candidate best = null;
        double nearest = REACH;
        for (var candidate : candidates.values()) {
            var at = place.apply(candidate.first.entityId());
            if (at.isEmpty()) continue;
            foreign.add(candidate.first.entityId());
            for (var end : ends) {
                double distance = at.get().distanceTo(end.position());
                if (distance <= nearest) {
                    nearest = distance;
                    best = candidate;
                }
            }
        }
        candidates.keySet().removeIf(foreign::contains);
        if (best != null) foreign.remove(best.first.entityId());
        return Optional.ofNullable(best);
    }

    /** Withheld bars that no read could place. They go back to the timing rules. */
    List<Candidate> unplaced(long now) {
        var late = candidates.values().stream().filter(c -> c.held && now - c.at >= UNPLACED).toList();
        late.forEach(c -> candidates.remove(c.first.entityId()));
        return late;
    }

    void clear() {
        candidates.clear();
        foreign.clear();
    }
}
