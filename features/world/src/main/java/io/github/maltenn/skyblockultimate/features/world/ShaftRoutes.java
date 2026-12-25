package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.features.world.RouteBook.Route;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * All Mineshafts are one island to Hypixel, but each kind is another map. A route saved in a known kind belongs to it,
 * and so does one with the kind's name in front, {@code TOPA_1} or {@code TOPA_1 left}, wherever it was saved.
 */
final class ShaftRoutes {
    static final String ISLAND = "mineshaft";
    private static final Pattern NAMED = Pattern.compile("[a-z]{4}_[a-z\\d](?= |$)");

    private ShaftRoutes() {}

    /** Whether a route may start here by itself. */
    static boolean fits(Route route, String kind) {
        var named = NAMED.matcher(route.key());
        return !named.lookingAt() || named.group().equals(kind.toLowerCase(Locale.ROOT));
    }

    /** Whether this route was made for this kind, so it starts on arrival however far away it is. */
    static boolean madeFor(Route route, String kind, Waypoints waypoints) {
        if (kind.isEmpty() || !fits(route, kind)) return false;
        if (NAMED.matcher(route.key()).lookingAt()) return true;
        List<Waypoint> own = waypoints.savedOn(ISLAND + "/" + kind);
        return route.stops().stream().anyMatch(stop -> own.contains(stop.waypoint()));
    }
}
