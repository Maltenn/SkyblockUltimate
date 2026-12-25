package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.LandingBook.Landing;
import java.util.List;
import java.util.Optional;

final class WarpPlanner {
    /** How far the target counts as from somewhere, in blocks, or -1 when that is not known (yet). */
    interface Travel {
        double from(Vec3 feet);
        double from(Landing landing);
    }

    record Rules(boolean ignoreHeight, long warpCost, long minSaving) {}
    record Suggestion(String id, Landing landing, double playerDistance, double warpDistance, double saving) {}

    /** Not everything is measured yet: ask again, and leave the last answer until then. */
    static final Suggestion LATER = new Suggestion("", null, 0, 0, 0);

    private WarpPlanner() {}

    static double distance(Vec3 a, Vec3 b, boolean horizontal) {
        return horizontal ? Math.hypot(a.x() - b.x(), a.z() - b.z()) : a.distanceTo(b);
    }

    static Optional<Suggestion> best(Vec3 player, Vec3 target, List<Landing> usable, Rules rules, String previous) {
        return best(player, target, usable, rules, previous, null);
    }

    /** @param ways compares what is left to walk, once a way leads the player there. Null: straight lines only */
    static Optional<Suggestion> best(Vec3 player, Vec3 target, List<Landing> usable, Rules rules, String previous, Travel ways) {
        if (player == null || target == null || usable == null || rules == null) return Optional.empty();
        double direct = distance(player, target, rules.ignoreHeight());
        double walk = ways == null ? -1 : ways.from(player);
        boolean waits = false;
        if (walk >= 0) direct = Math.max(direct, walk);
        if (!Double.isFinite(direct)) return Optional.empty();
        Suggestion best = null;
        Suggestion current = null;
        for (Landing landing : usable) {
            if (landing == null || landing.id() == null) continue;
            double cost = distance(landing.center(), target, rules.ignoreHeight()) + rules.warpCost();
            if (direct - cost < rules.minSaving()) continue;
            if (walk >= 0) {
                // No way is shorter than the straight line, so what failed above needs no search.
                double measured = ways.from(landing);
                waits |= measured < 0;
                cost = Math.max(cost, measured + rules.warpCost());
                if (measured < 0 || direct - cost < rules.minSaving()) continue;
            }
            var option = new Suggestion(landing.id(), landing, direct, cost, direct - cost);
            if (landing.id().equals(previous)) current = option;
            if (best == null || cost < best.warpDistance()
                    || (cost == best.warpDistance() && option.id().compareTo(best.id()) < 0)) best = option;
        }
        if (waits) return Optional.of(LATER);
        if (current != null && current.warpDistance() - best.warpDistance() < 10) return Optional.of(current);
        return Optional.ofNullable(best);
    }
}
