package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Places to look at that come with the mod, for a player who has found none yet. Each is a block somebody stood in,
 * beside the thing itself, and not checked live. What the player found comes first, and none of these is ever saved.
 */
final class HuntPlaces {
    private static final Map<String, List<Vec3>> BUNDLED = load();

    private HuntPlaces() {}

    /** The blocks to stand in, by their lowest corner. */
    static List<Vec3> of(String what) {
        return BUNDLED.getOrDefault(what, List.of());
    }

    /**
     * Without those the player knows better. A find stands for the one place nearest to it, so that it does not
     * hide a neighbour as well.
     */
    static List<Vec3> without(List<Vec3> places, List<Vec3> finds, double within) {
        if (places.isEmpty() || finds.isEmpty()) return places;
        var found = new HashSet<Vec3>();
        for (var find : finds) {
            var nearest = Collections.min(places, Comparator.comparingDouble(find::distanceTo));
            if (nearest.distanceTo(find) <= within) found.add(nearest);
        }
        return places.stream().filter(place -> !found.contains(place)).toList();
    }

    private static Map<String, List<Vec3>> load() {
        try (var stream = HuntPlaces.class.getResourceAsStream("/data/foraging/hunt_places.csv")) {
            if (stream != null) return parse(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // The player's own finds still lead.
        }
        return Map.of();
    }

    static Map<String, List<Vec3>> parse(String csv) {
        var places = new HashMap<String, List<Vec3>>();
        for (String line : csv.lines().toList()) {
            String[] row = line.split(",", -1);
            if (line.startsWith("#") || row.length != 5) continue;
            try {
                var place = new Vec3(Integer.parseInt(row[1]), Integer.parseInt(row[2]), Integer.parseInt(row[3]));
                places.computeIfAbsent(row[0], ignored -> new ArrayList<>()).add(place);
            } catch (NumberFormatException header) {
                // The header, or a damaged row.
            }
        }
        places.replaceAll((what, list) -> List.copyOf(list));
        return Map.copyOf(places);
    }
}
