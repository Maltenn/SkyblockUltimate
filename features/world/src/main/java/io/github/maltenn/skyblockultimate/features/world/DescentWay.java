package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A way to the bottom of the Deep Caverns, with the layer (from one) of each stop. A player's own way has no layers. */
record DescentWay(RouteBook.Route route, List<Integer> layers) {
    record Join(DescentWay way, int stop) {}

    static final String NAME = "Deep Caverns Descent";
    private static final String HEADER = "way,stop,layer,x,y,z,source,note";
    private static final Set<String> SOURCES = Set.of("RECORDED", "SKYHANNI_REPO");
    /** A stop this much above the player is out of reach without climbing back. */
    private static final int STEP_UP = 2;
    /** Bundled and own ways end near each other, unless the own one is from the map before patch 0.28 (360 blocks off). */
    private static final int SAME_MAP = 250;
    /** The way from the top first, then those from the lifts. */
    static final List<DescentWay> BUNDLED = load();

    private static List<DescentWay> load() {
        try (var input = DescentWay.class.getResourceAsStream("/data/world/deep_caverns_route.csv")) {
            return input == null ? List.of() : parse(new String(input.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            return List.of();
        }
    }

    /** All or nothing: a way with a hole would lead through rock. */
    static List<DescentWay> parse(String csv) {
        Map<String, List<RouteBook.Stop>> stops = new LinkedHashMap<>();
        Map<String, List<Integer>> layers = new LinkedHashMap<>();
        try {
            for (String row : csv.lines().map(String::strip).toList()) {
                if (row.isEmpty() || row.startsWith("#") || row.equals(HEADER)) continue;
                String[] fields = row.split(",", 8);
                if (fields.length != 8 || !SOURCES.contains(fields[6])) return List.of();
                var way = stops.computeIfAbsent(fields[0], ignored -> new ArrayList<>());
                var depth = layers.computeIfAbsent(fields[0], ignored -> new ArrayList<>());
                int number = Integer.parseInt(fields[1]);
                int layer = Integer.parseInt(fields[2]);
                if (number != way.size() + 1 || layer < 1 || layer > DescentLayers.NAMES.size()
                        || !depth.isEmpty() && (layer < depth.getLast() || layer > depth.getLast() + 1)) return List.of();
                var block = MirrorPoint.parse(fields[3] + "," + fields[4] + "," + fields[5]);
                way.add(new RouteBook.Stop(number, new Waypoint(NAME + " " + number, block.x(), block.y(), block.z(), -1)));
                depth.add(layer);
            }
        } catch (IllegalArgumentException invalid) {
            return List.of();
        }
        List<DescentWay> ways = new ArrayList<>();
        for (var entry : stops.entrySet()) {
            var depth = layers.get(entry.getKey());
            if (depth.size() < 2 || depth.getLast() != DescentLayers.NAMES.size()) return List.of();
            ways.add(new DescentWay(new RouteBook.Route(RouteBook.fold(NAME), NAME, List.copyOf(entry.getValue())),
                    List.copyOf(depth)));
        }
        return List.copyOf(ways);
    }

    /** The player's own way wins, or the bundled ones. */
    static List<DescentWay> of(RouteBook.Route own) {
        if (own == null || !BUNDLED.isEmpty() && own.stops().getLast().waypoint().center()
                .distanceTo(BUNDLED.getFirst().route.stops().getLast().waypoint().center()) > SAME_MAP) return BUNDLED;
        return List.of(new DescentWay(own, List.of()));
    }

    /** The layer of a stop, or 0 when the way does not say. */
    int layer(int stop) { return layers.isEmpty() ? 0 : layers.get(stop); }

    /**
     * Where a player picks the way up: the nearest stop of this layer (0 for any) that needs no climb. A difference in
     * height counts three times, since a floor lies between. If every stop is above, the one that leads out of the layer.
     */
    static Join join(List<DescentWay> ways, Vec3 feet, int layer) {
        Join best = null, last = null;
        double least = Double.MAX_VALUE;
        for (DescentWay way : ways) {
            var stops = way.route.stops();
            for (int i = 0; i < stops.size(); i++) {
                if (layer != 0 && way.layer(i) != 0 && way.layer(i) != layer) continue;
                Waypoint stop = stops.get(i).waypoint();
                if (last == null || last.way == way) last = new Join(way, i);
                double below = feet.y() - (stop.y() + 1);
                if (below < -STEP_UP) continue;
                double cost = Math.hypot(feet.x() - stop.x() - 0.5, feet.z() - stop.z() - 0.5) + 3 * Math.abs(below);
                if (cost < least) {
                    least = cost;
                    best = new Join(way, i);
                }
            }
        }
        return best != null ? best : last != null ? last : new Join(ways.getFirst(), 0);
    }
}
