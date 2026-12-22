package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.world.BodySeen;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** One instance per enchant. Keep even the ids above the cap for the next distance check. */
final class Crowd {
    record Count(int counted, int seen) {}

    private Set<Integer> previous = Set.of();

    Count count(List<BodySeen> bodies, Vec3 self, DistanceEnchant kind) {
        return count(bodies, self, kind, true);
    }

    Count count(List<BodySeen> bodies, Vec3 self, DistanceEnchant kind, boolean includeOwn) {
        var nearby = new HashSet<Integer>();
        for (var body : bodies) {
            if (!body.type().equals(kind.bodyType())) continue;
            if (kind == DistanceEnchant.LEGION && !body.variant().equals("real")) continue;
            if (kind == DistanceEnchant.BOBBIN && body.variant().equals("npc")) continue;
            if (!includeOwn && body.variant().equals("own")) continue;
            double limit = kind.radius() + (previous.contains(body.id()) ? 1 : 0);
            if (self.distanceTo(body.position()) <= limit) nearby.add(body.id());
        }
        previous = nearby;
        return new Count(Math.min(kind.cap(), nearby.size()), nearby.size());
    }

    void reset() {
        previous = Set.of();
    }
}
