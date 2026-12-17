package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.LandingBook.Landing;
import java.util.List;
import java.util.Optional;

final class WarpPlanner {
    record Rules(boolean ignoreHeight, long warpCost, long minSaving) {}
    record Suggestion(String id, Landing landing, double playerDistance, double warpDistance, double saving) {}

    private WarpPlanner() {}

    static double distance(Vec3 a, Vec3 b, boolean horizontal) {
        return horizontal ? Math.hypot(a.x() - b.x(), a.z() - b.z()) : a.distanceTo(b);
    }

    static Optional<Suggestion> best(Vec3 player, Vec3 target, List<Landing> usable, Rules rules, String previous) {
        if (player == null || target == null || usable == null || rules == null) return Optional.empty();
        double direct = distance(player, target, rules.ignoreHeight());
        if (!Double.isFinite(direct)) return Optional.empty();
        Suggestion best = null;
        Suggestion current = null;
        for (Landing landing : usable) {
            if (landing == null || landing.id() == null) continue;
            double cost = distance(landing.center(), target, rules.ignoreHeight()) + rules.warpCost();
            if (direct - cost < rules.minSaving()) continue;
            var option = new Suggestion(landing.id(), landing, direct, cost, direct - cost);
            if (landing.id().equals(previous)) current = option;
            if (best == null || cost < best.warpDistance()
                    || (cost == best.warpDistance() && option.id().compareTo(best.id()) < 0)) best = option;
        }
        if (current != null && current.warpDistance() - best.warpDistance() < 10) return Optional.of(current);
        return Optional.ofNullable(best);
    }
}
