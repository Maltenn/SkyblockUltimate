package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.core.world.WaypointSet.Group;
import io.github.maltenn.skyblockultimate.core.world.WaypointSet.Point;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;

/** Resolve destinations and replacements once, so confirm applies exactly the preview. */
public final class WaypointImport {
    private WaypointImport() {}

    /**
     * @param group what was read
     * @param replaced how many saved waypoints go for it
     */
    public record Change(String island, boolean ordered, List<String> removes, List<Waypoint> puts, Group group, int replaced) {
        public Change {
            removes = List.copyOf(removes);
            puts = List.copyOf(puts);
        }
    }

    public record Plan(List<Change> changes, List<String> lines) {
        public Plan {
            changes = List.copyOf(changes);
            lines = List.copyOf(lines);
        }

        public void apply(Waypoints store) {
            for (var c : changes) c.removes().forEach(name -> store.remove(c.island(), name));
            for (var c : changes) c.puts().forEach(w -> store.put(c.island(), w));
        }

        public String summary() {
            return totals(changes);
        }
    }

    private static String totals(List<Change> changes) {
        int points = changes.stream().mapToInt(c -> c.puts().size()).sum();
        long routes = changes.stream().filter(Change::ordered).count();
        var islands = changes.stream().map(Change::island).distinct().toList();
        return points + (points == 1 ? " waypoint" : " waypoints")
                + (routes == 0 ? "" : " into " + routes + (routes == 1 ? " route" : " routes"))
                + (islands.isEmpty() ? "" : " on " + String.join(", ", islands));
    }

    private static final class Destination {
        final Map<String, Waypoint> saved = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        final Map<String, List<String>> oldRoutes = new HashMap<>();
        final Set<String> taken = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        final Set<String> routes = new TreeSet<>();
        final Set<String> removed = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

        Destination(List<Waypoint> saved) {
            Map<String, Set<Integer>> numbers = new HashMap<>();
            for (Waypoint w : saved) {
                this.saved.put(w.name(), w);
                RouteNames.parse(w.name()).ifPresent(stop -> {
                    String key = RouteNames.fold(stop.name());
                    numbers.computeIfAbsent(key, k -> new TreeSet<>()).add(stop.number());
                    oldRoutes.computeIfAbsent(key, k -> new ArrayList<>()).add(w.name());
                });
            }
            oldRoutes.keySet().removeIf(key -> numbers.get(key).size() < 2);
        }

        String uniqueRoute(String base) {
            String name = WaypointSet.cut(base, 28);
            for (int n = 2; !routes.add(RouteNames.fold(name)); n++) {
                String suffix = " " + n;
                name = WaypointSet.cut(base, 28 - suffix.length()) + suffix;
            }
            return name;
        }

        String unique(String base) {
            String name = base;
            for (int n = 2; !taken.add(name); n++) {
                String suffix = " " + n;
                name = WaypointSet.cut(base, 32 - suffix.length()) + suffix;
            }
            return name;
        }
    }

    public static Plan plan(List<Group> groups, Optional<String> currentIsland,
            Function<String, List<Waypoint>> savedOn) {
        Map<String, Destination> destinations = new HashMap<>();
        var changes = new ArrayList<Change>();
        var lines = new ArrayList<String>();
        // Reserve complete routes first. A plain duplicate must never rename a numbered stop.
        for (Group group : groups.stream().sorted((a, b) -> Boolean.compare(b.ordered(), a.ordered())).toList()) {
            if (group.points().isEmpty()) continue;
            String island = group.island().or(() -> currentIsland).orElse("");
            if (island.isEmpty()) {
                lines.add("Skipped " + group.name() + ": join SkyBlock first or use a format that names the island");
                continue;
            }
            var dest = destinations.computeIfAbsent(island, id -> new Destination(savedOn.apply(id)));
            var removes = new ArrayList<String>();
            var puts = new ArrayList<Waypoint>();
            String name = group.name();
            if (group.ordered()) {
                if (group.points().size() > 999) throw new IllegalArgumentException("maximum 999 stops per route");
                name = dest.uniqueRoute(name);
                String key = RouteNames.fold(name);
                removes.addAll(dest.oldRoutes.getOrDefault(key, List.of()));
                if (key.equals("route")) removes.addAll(dest.oldRoutes.getOrDefault("", List.of()));
                dest.removed.addAll(removes);
            }
            int replacements = removes.size();
            for (var point : group.points()) {
                String label = dest.unique(group.ordered() ? name + " " + (puts.size() + 1) : point.name());
                if (!dest.removed.contains(label) && dest.saved.containsKey(label)) replacements++;
                puts.add(styled(label, point, dest.saved.get(label)));
            }
            changes.add(new Change(island, group.ordered(), removes, puts, group, replacements));
            lines.add(name + " → " + island + ": " + puts.size() + (group.ordered() ? " stops" : " points")
                    + " (replaces " + replacements + ")");
        }
        lines.add("Total: " + totals(changes));
        return new Plan(changes, lines);
    }

    /** What the text leaves open about the look comes from the saved place it replaces, as when a place is set by hand. */
    private static Waypoint styled(String name, Point point, Waypoint old) {
        if (old == null || point.mark() != null) {
            return new Waypoint(name, point.x(), point.y(), point.z(), point.argb(),
                    point.mark() == null ? Waypoint.Mark.FULL : point.mark(), point.shown());
        }
        int rgb = point.argb() == WaypointReader.DEFAULT ? old.argb() : point.argb();
        return new Waypoint(name, point.x(), point.y(), point.z(), old.argb() & 0xFF000000 | rgb & 0xFFFFFF,
                old.mark(), point.shown());
    }

    /** One single-use offer, with caller-supplied time in milliseconds. */
    public static final class Pending {
        private Plan waiting;
        private long started;

        public void preview(Plan plan, long now) {
            waiting = plan.changes().isEmpty() ? null : plan;
            started = now;
        }

        public void cancel() {
            waiting = null;
        }

        public Plan confirm(long now) {
            Plan plan = waiting;
            cancel();
            if (plan == null || now < started || now - started >= 60_000) {
                throw new IllegalArgumentException("no import waiting");
            }
            return plan;
        }
    }
}
