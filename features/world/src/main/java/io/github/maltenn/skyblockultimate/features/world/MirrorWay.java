package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;

/** A room's route in use. Its stops are the lowest corner of each platform; {@code own} says the player made it. */
record MirrorWay(RouteBook.Route route, MirrorCatalog.Layout layout, boolean own, String key) {
    /** Feet seen from a stop's block: standing on the middle of any platform is distance zero. */
    Vec3 local(Vec3 feet) {
        double aside = (layout.size() - 1) / 2.0;
        return feet.add(-aside, -1, -aside);
    }

    double squared(Vec3 feet, RouteBook.Stop stop) {
        return RouteWalker.squared(local(feet), stop.waypoint(), false);
    }

    double nearest(Vec3 feet) {
        double min = Double.POSITIVE_INFINITY;
        for (var stop : route.stops()) min = Math.min(min, squared(feet, stop));
        return min;
    }

    Box box(Waypoint stop) {
        return new Box(new Vec3(stop.x(), stop.y(), stop.z()),
                new Vec3(stop.x() + layout.size(), stop.y() + 1, stop.z() + layout.size()));
    }

    Vec3 middle(Waypoint stop) {
        return new Vec3(stop.x() + layout.size() / 2.0, stop.y() + .5, stop.z() + layout.size() / 2.0);
    }
}
