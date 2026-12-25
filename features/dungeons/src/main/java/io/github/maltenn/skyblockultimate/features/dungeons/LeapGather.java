package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

/**
 * Who has leaped to you while you hold a spot. A leap is a teammate who stands beside you now and was far away, or not to
 * be seen, one read ago. No list of spots, so it works wherever a party waits.
 */
final class LeapGather {
    /** Blocks: beside you, further than anybody runs between two reads, and what still counts as holding a spot. */
    static final double BESIDE = 4, JUMP = 12, HOLD = 3, LEFT = 8;
    static final long STILL = 1_000, WAIT = 15_000, SHOW_ALL = 3_000;

    record Count(List<String> here, List<String> missing) {
        boolean all() { return missing.isEmpty(); }
    }

    private final Set<String> here = new LinkedHashSet<>();
    private Map<String, Vec3> before = Map.of();
    private Vec3 spot;
    private long since, last, full = -1;

    /** @param living every living teammate, @param seen where those in sight stand. Null while nobody has come. */
    Count update(Vec3 feet, Collection<String> living, Map<String, Vec3> seen, long now) {
        var were = before;
        before = Map.copyOf(seen);
        if (spot == null || feet.distanceTo(spot) > (here.isEmpty() ? HOLD : LEFT)) {
            // You moved on, or leaped yourself: whoever is around you now did not come to you.
            forget();
            spot = feet;
            since = now;
            return null;
        }
        if (now - since < STILL) return null;
        boolean came = false;
        for (var mate : seen.entrySet()) {
            if (mate.getValue().distanceTo(feet) > BESIDE) continue;
            var was = were.get(mate.getKey());
            came |= (was == null || was.distanceTo(mate.getValue()) > JUMP) && !here.contains(mate.getKey());
        }
        if (came || !here.isEmpty()) {
            for (var mate : seen.entrySet()) if (mate.getValue().distanceTo(feet) <= BESIDE) here.add(mate.getKey());
        }
        if (came) last = now;
        here.retainAll(new HashSet<>(living));
        if (here.isEmpty()) return null;
        var missing = living.stream().filter(name -> !here.contains(name)).toList();
        if (!missing.isEmpty()) full = -1;
        else if (full < 0) full = now;
        if (full >= 0 ? now - full > SHOW_ALL : now - last > WAIT) {
            forget();
            // The next gathering here begins with the next leap.
            return null;
        }
        return new Count(List.copyOf(here), missing);
    }

    void reset() {
        forget();
        before = Map.of();
        spot = null;
    }

    private void forget() {
        here.clear();
        full = -1;
    }
}
