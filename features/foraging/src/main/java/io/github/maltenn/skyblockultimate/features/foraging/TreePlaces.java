package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Trees that come with the mod, from trees.csv. Whether one stands right now is only known from looking at it. */
final class TreePlaces {
    record Place(String kind, ForestTree.Size size, Vec3 at, boolean guarded) {
        ForestTree tree() {
            var tree = new ForestTree(kind, size, at, true);
            tree.guarded = guarded;
            return tree;
        }
    }

    static final List<Place> GALATEA = load();

    private TreePlaces() {}

    private static List<Place> load() {
        try (var stream = TreePlaces.class.getResourceAsStream("/data/foraging/trees.csv")) {
            if (stream != null) return parse(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // The trees the player cuts are still known.
        }
        return List.of();
    }

    static List<Place> parse(String csv) {
        var places = new ArrayList<Place>();
        for (String line : csv.lines().toList()) {
            String[] row = line.split(",", -1);
            if (line.startsWith("#") || row.length != 6) continue;
            try {
                places.add(new Place(row[0], row[1].equals("big") ? ForestTree.Size.BIG : ForestTree.Size.SMALL,
                        new Vec3(Integer.parseInt(row[2]), Integer.parseInt(row[3]), Integer.parseInt(row[4])), row[5].equals("yes")));
            } catch (NumberFormatException header) {
                // The header, or a damaged row.
            }
        }
        return List.copyOf(places);
    }
}
