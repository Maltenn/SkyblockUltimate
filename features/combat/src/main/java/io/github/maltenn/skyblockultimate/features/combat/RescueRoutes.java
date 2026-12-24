package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

final class RescueRoutes {
    static final List<String> KEYS = List.of("mage_D", "mage_C", "mage_B", "mage_A", "mage_S",
            "barbarian_D", "barbarian_C", "barbarian_B", "barbarian_A", "barbarian_S");
    /** Keys as in {@link #KEYS}, with the layout's number behind it where a tier has more than one. */
    private static final Map<String, List<Vec3>> BUNDLED = bundled();
    private final Map<String, List<Vec3>> learned = new LinkedHashMap<>();

    record Path(List<Vec3> stops, String source) {
        static final Path EMPTY = new Path(List.of(), "none");
    }

    private static Map<String, List<Vec3>> bundled() {
        var routes = new LinkedHashMap<String, List<Vec3>>();
        for (var row : RescuePlaces.rows("rescue_routes")) {
            String key = row[0] + "_" + row[1];
            if (!KEYS.contains(key.replaceFirst("_S[12]$", "_S")) || !RescuePlaces.OPEN_SOURCES.contains(row[6])) continue;
            var stops = routes.computeIfAbsent(key, ignored -> new ArrayList<>());
            if (Integer.parseInt(row[2]) != stops.size() + 1) throw new IllegalArgumentException(key);
            stops.add(point(row, 3));
        }
        routes.replaceAll((key, stops) -> List.copyOf(stops));
        return Map.copyOf(routes);
    }

    private static Vec3 point(String[] fields, int offset) {
        return new Vec3(Integer.parseInt(fields[offset]), Integer.parseInt(fields[offset + 1]),
                Integer.parseInt(fields[offset + 2]));
    }

    static RescueRoutes parse(String text) {
        var result = new RescueRoutes();
        if (text.isEmpty() || text.length() > 60000) return result;
        try {
            for (String entry : text.split("\\|", -1)) {
                int split = entry.indexOf('=');
                if (split < 1) return new RescueRoutes();
                String key = entry.substring(0, split);
                if (!KEYS.contains(key) || result.learned.containsKey(key)) return new RescueRoutes();
                var stops = new ArrayList<Vec3>();
                for (String xyz : entry.substring(split + 1).split(";", -1)) {
                    String[] parts = xyz.split(",", -1);
                    if (parts.length != 3 || stops.size() >= RescueBook.LIMIT) return new RescueRoutes();
                    stops.add(point(parts, 0));
                }
                result.learned.put(key, List.copyOf(stops));
            }
        } catch (NumberFormatException invalid) {
            return new RescueRoutes();
        }
        return result;
    }

    String encode() {
        var entries = new StringJoiner("|");
        learned.forEach((key, points) -> {
            var stops = new StringJoiner(";");
            for (var p : points) stops.add((int) p.x() + "," + (int) p.y() + "," + (int) p.z());
            entries.add(key + "=" + stops);
        });
        return entries.toString();
    }

    Path get(String key, boolean bundled) {
        return get(key, bundled, "1");
    }

    Path get(String key, boolean bundled, String layout) {
        if (learned.containsKey(key)) return new Path(learned.get(key), "learned");
        var ready = BUNDLED.getOrDefault(key, BUNDLED.get(key + layout));
        return bundled && ready != null ? new Path(ready, "bundled") : Path.EMPTY;
    }

    static boolean hasLayouts(String key) {
        return BUNDLED.containsKey(key + "2");
    }

    boolean save(String key, List<Vec3> points, boolean record, boolean bundled) {
        return save(key, points, record, bundled, "1");
    }

    boolean save(String key, List<Vec3> points, boolean record, boolean bundled, String layout) {
        if (!KEYS.contains(key) || points.size() < 4 || points.size() >= RescueBook.LIMIT) return false;
        var old = get(key, bundled, layout);
        double best = length(old.stops());
        // Nobody knows which layout this run was, so it has to beat both.
        if (old.source().equals("bundled") && hasLayouts(key)) {
            best = Math.min(length(BUNDLED.get(key + "1")), length(BUNDLED.get(key + "2")));
        }
        if (!record && !old.stops().isEmpty() && length(points) > .9 * best) return false;
        learned.put(key, List.copyOf(points));
        return true;
    }

    private static double length(List<Vec3> points) {
        double sum = 0;
        for (int i = 1; i < points.size(); i++) sum += points.get(i).distanceTo(points.get(i - 1));
        return sum;
    }

    void forget(String key) {
        if (key.equals("all")) learned.clear();
        else learned.remove(key);
    }
}
