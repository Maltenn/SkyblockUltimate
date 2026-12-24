package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Where to stand for hotspots and where wormholes open, as it comes with the mod. A place is where somebody stood, not
 * the middle of the spot, and not checked live. Never saved or counted as seen. Read on first use, so only when something would show it.
 */
final class FishingPlaces {
    static final String HOTSPOT = "hotspot", WORMHOLE = "wormhole";
    /** Four live Hub hotspots were 6 to 8 blocks from the place meant for them, and 14 or more from any other. */
    static final double SAME = 10;
    private static final Map<String, List<Vec3>> BUNDLED = load();

    private FishingPlaces() {}

    /** Feet or water height, in the middle of the block. */
    static List<Vec3> of(String kind, String island) {
        return BUNDLED.getOrDefault(kind + " " + island, List.of());
    }

    /** Without those the player has seen. A sighting stands for the one place nearest to it: some are only 4 blocks apart. */
    static List<Vec3> unseen(String kind, String island, List<Vec3> seen) {
        var places = of(kind, island);
        if (places.isEmpty() || seen.isEmpty()) return places;
        var known = new HashSet<Vec3>();
        for (var spot : seen) {
            var nearest = nearest(places, spot, SAME);
            if (nearest != null) known.add(nearest);
        }
        return places.stream().filter(place -> !known.contains(place)).toList();
    }

    /** Null when none is within this many blocks. */
    static Vec3 nearest(List<Vec3> places, Vec3 point, double limit) {
        Vec3 best = null;
        for (var place : places) {
            double distance = point.distanceTo(place);
            if (distance <= limit) {
                limit = distance;
                best = place;
            }
        }
        return best;
    }

    private static Map<String, List<Vec3>> load() {
        try (var stream = FishingPlaces.class.getResourceAsStream("/data/fishing/fishing_places.csv")) {
            if (stream != null) return parse(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // The player's own sightings still work.
        }
        return Map.of();
    }

    static Map<String, List<Vec3>> parse(String csv) {
        var places = new HashMap<String, List<Vec3>>();
        for (String line : csv.lines().toList()) {
            String[] row = line.split(",", -1);
            if (line.startsWith("#") || row.length != 6) continue;
            try {
                var place = new Vec3(Integer.parseInt(row[2]) + .5, Integer.parseInt(row[3]), Integer.parseInt(row[4]) + .5);
                places.computeIfAbsent(row[0] + " " + row[1], ignored -> new ArrayList<>()).add(place);
            } catch (NumberFormatException header) {
                // The header, or a damaged row.
            }
        }
        places.replaceAll((what, list) -> List.copyOf(list));
        return Map.copyOf(places);
    }
}
