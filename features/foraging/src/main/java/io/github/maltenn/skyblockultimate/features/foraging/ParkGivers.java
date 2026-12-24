package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Where to look for a quest giver this profile has not seen yet. Not checked live: what the player saw comes first. */
final class ParkGivers {
    /** @param feet where to stand, beside the NPC */
    record Place(String island, Vec3 feet) {}

    static final Map<String, Place> BUNDLED = load();

    private ParkGivers() {}

    static Optional<Place> find(String npc, String island) {
        return Optional.ofNullable(BUNDLED.get(npc)).filter(place -> place.island.equals(island));
    }

    private static Map<String, Place> load() {
        try (var stream = ParkGivers.class.getResourceAsStream("/data/foraging/park_givers.csv")) {
            if (stream != null) return parse(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // Tags and the player's own sightings still lead.
        }
        return Map.of();
    }

    static Map<String, Place> parse(String csv) {
        Map<String, Place> places = new HashMap<>();
        for (String line : csv.lines().toList()) {
            String[] row = line.split(",", -1);
            if (line.startsWith("#") || row.length != 7) continue;
            try {
                places.put(row[0], new Place(row[1], new Vec3(Integer.parseInt(row[2]) + .5, Integer.parseInt(row[3]),
                        Integer.parseInt(row[4]) + .5)));
            } catch (NumberFormatException header) {
                // The header, or a damaged row.
            }
        }
        return Map.copyOf(places);
    }
}
