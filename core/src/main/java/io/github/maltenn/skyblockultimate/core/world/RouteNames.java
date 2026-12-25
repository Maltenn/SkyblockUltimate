package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.core.world.WaypointSet.Group;
import io.github.maltenn.skyblockultimate.core.world.WaypointSet.Point;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;

/** The saved-name convention shared with world.ordered_route, without a feature dependency. */
public final class RouteNames {
    private static final Pattern STOP = Pattern.compile("(?:(.+?)[\\s#:]+)?([0-9]{1,3})");

    record Stop(String name, int number) {}

    private RouteNames() {}

    static String fold(String name) {
        return name.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    static Optional<Stop> parse(String name) {
        var match = STOP.matcher(name.strip());
        if (!match.matches()) return Optional.empty();
        int number = Integer.parseInt(match.group(2));
        String prefix = match.group(1) == null ? "" : match.group(1).replaceFirst("[\\s#:]+$", "");
        return number == 0 ? Optional.empty() : Optional.of(new Stop(prefix, number));
    }

    /** The folded names of the routes among these: names with at least two numbered stops. */
    public static Set<String> routes(List<Waypoint> points) {
        var numbers = new HashMap<String, Set<Integer>>();
        for (var w : points) {
            parse(w.name()).ifPresent(stop -> numbers.computeIfAbsent(fold(stop.name()), key -> new HashSet<>()).add(stop.number()));
        }
        numbers.values().removeIf(stops -> stops.size() < 2);
        return Set.copyOf(numbers.keySet());
    }

    /** Whether this is a stop of one of these {@link #routes}. */
    public static boolean stopOf(String name, Set<String> routes) {
        return parse(name).filter(stop -> routes.contains(fold(stop.name()))).isPresent();
    }

    public static List<Group> groupsOf(List<Waypoint> saved, String island) {
        return groupsOf(saved, island, Optional.empty());
    }

    public static List<Group> groupsOf(List<Waypoint> saved, String island, Optional<String> filter) {
        record Route(String name, TreeMap<Integer, Point> stops) {}
        var routes = new TreeMap<String, Route>();
        var points = new ArrayList<Point>();
        for (var w : saved) {
            Point point = new Point(w.name(), w.x(), w.y(), w.z(), w.argb(), w.mark(), w.shown());
            points.add(point);
            parse(w.name()).ifPresent(stop -> routes.computeIfAbsent(fold(stop.name()),
                    key -> new Route(stop.name().isEmpty() ? "Route" : stop.name(), new TreeMap<>()))
                    .stops().putIfAbsent(stop.number(), point));
        }
        var groups = new ArrayList<Group>();
        var used = new HashSet<Point>();
        for (Route route : routes.values()) {
            if (route.stops().size() < 2) continue;
            var group = new Group(route.name(), Optional.of(island), true, List.copyOf(route.stops().values()));
            if (filter.isPresent()) {
                if (fold(route.name()).equals(fold(filter.get()))) return List.of(group);
            } else {
                groups.add(group);
                used.addAll(group.points());
            }
        }
        points.removeIf(used::contains);
        if (filter.isEmpty() && !points.isEmpty()) {
            groups.add(new Group("Waypoints", Optional.of(island), false, points));
        }
        return List.copyOf(groups);
    }
}
