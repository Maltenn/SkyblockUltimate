package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.BurrowTracker.Burrow;
import java.util.ArrayList;
import java.util.List;

final class BurrowOrder {
    private BurrowOrder() {}

    static List<Burrow> order(List<Burrow> all, Vec3 player, String previousFirstId, int max) {
        var remaining = new ArrayList<>(all);
        var result = new ArrayList<Burrow>();
        Vec3 origin = player;
        while (!remaining.isEmpty() && result.size() < max) {
            Burrow best = remaining.getFirst();
            Burrow previous = null;
            for (var b : remaining) {
                if (b.centre().distanceTo(origin) < best.centre().distanceTo(origin)) best = b;
                if (b.id().equals(previousFirstId)) previous = b;
            }
            if (result.isEmpty() && previous != null) {
                double old = previous.centre().distanceTo(player);
                double near = best.centre().distanceTo(player);
                if (old - near < 3 || near > old * .85) best = previous;
            }
            result.add(best);
            remaining.remove(best);
            origin = best.centre();
        }
        return List.copyOf(result);
    }
}
