package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;

/** A view over saved waypoints, in add order on input and numeric order on output. */
final class RouteBook {
    record Stop(int number, Waypoint waypoint) {}
    record Route(String key, String name, List<Stop> stops) {
        /** Saved with best times, so it must be the same after a game restart. A hashCode is not: it covers an enum. */
        int version() {
            int version = key.hashCode();
            for (Stop stop : stops) {
                Waypoint at = stop.waypoint();
                for (int part : new int[] {stop.number(), at.x(), at.y(), at.z()}) version = 31 * version + part;
            }
            return version;
        }
    }
    record Parsed(String key, String name, int number) {}

    private static final Pattern NUMBERED = Pattern.compile("(?:(.+?)[\\s#:]+)?([0-9]{1,3})");

    private RouteBook() {}

    static boolean reserved(String key) {
        return key.startsWith("race ") || key.equals("deep caverns descent");
    }

    private static final Pattern SPACE = Pattern.compile("\\s+");
    private static final Pattern TRAILING = Pattern.compile("[\\s#:]+$");

    static String fold(String name) {
        return SPACE.matcher(name.strip()).replaceAll(" ").toLowerCase(Locale.ROOT);
    }

    static Optional<Parsed> parse(String text) {
        var match = NUMBERED.matcher(text.strip());
        if (!match.matches()) return Optional.empty();
        int number = Integer.parseInt(match.group(2));
        String name = match.group(1) == null ? "" : TRAILING.matcher(match.group(1)).replaceFirst("");
        return number == 0 ? Optional.empty()
                : Optional.of(new Parsed(fold(name), name.isEmpty() ? "Route" : name, number));
    }

    static List<Route> from(List<Waypoint> saved) {
        record Group(String name, TreeMap<Integer, Stop> stops) {}
        var groups = new TreeMap<String, Group>();
        for (Waypoint w : saved) {
            parse(w.name()).ifPresent(p -> groups.computeIfAbsent(p.key(), k -> new Group(p.name(), new TreeMap<>()))
                    .stops().putIfAbsent(p.number(), new Stop(p.number(), w)));
        }
        List<Route> routes = new ArrayList<>();
        groups.forEach((key, group) -> {
            if (group.stops().size() >= 2)
                routes.add(new Route(key, group.name(), List.copyOf(group.stops().values())));
        });
        return List.copyOf(routes);
    }

    static Set<String> stopNames(List<Route> routes) {
        Set<String> names = new HashSet<>();
        for (Route route : routes)
            for (Stop stop : route.stops()) names.add(stop.waypoint().name().toLowerCase(Locale.ROOT));
        return names;
    }

    static Optional<Route> find(List<Route> routes, String wanted) {
        String key = fold(wanted);
        if (key.equals("route") && !routes.isEmpty() && routes.getFirst().key().isEmpty())
            return Optional.of(routes.getFirst());
        return routes.stream().filter(r -> r.key().equals(key)).findFirst();
    }
}
