package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.LandingBook.Landing;

/**
 * For players who teleport over the Hub during Diana's event: the straight line, and what high ground and tree tops on it
 * cost, in blocks. The same estimate as the burrow route's.
 */
final class WarpFlight implements WarpPlanner.Travel {
    private final TravelTimes times;
    private final boolean flat;
    private Vec3 target;

    WarpFlight(TravelTimes times, boolean flat) {
        this.times = times;
        this.flat = flat;
    }

    WarpFlight to(Vec3 next) {
        target = next;
        return this;
    }

    @Override
    public double from(Vec3 feet) {
        return WarpPlanner.distance(feet, target, flat) + times.detour(feet, target) / times.rate();
    }

    @Override
    public double from(Landing landing) {
        return from(landing.center());
    }
}
