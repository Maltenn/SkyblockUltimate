package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.features.world.AreaAtlas.Point;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** Areas, NPCs and other places that come with the mod. Read when first asked for, which is when a command is typed. */
final class AreaPlaces {
    enum Kind {
        AREA,
        /** A house or cave. Not every one has a sidebar name of its own. */
        INSIDE,
        NPC,
        PLACE;

        boolean area() { return this == AREA || this == INSIDE; }
    }

    /** @param folded the name as it is compared */
    record Place(String island, Kind kind, String name, String folded, List<Point> points) {}

    /** Chosen by hand: the number of points does not tell. The two of the Hub's Castle are doors. */
    private static final Map<String, Set<String>> EACH = Map.of("safari", Set.of("Safari Bell"));

    private static final class Loaded {
        private static final Map<String, List<Place>> BUNDLED = load();
    }

    private AreaPlaces() {}

    /** Whether the points of a name are different things to visit one after the other, not doors of one place. */
    static boolean each(String island, Kind kind, String name) {
        return kind == Kind.PLACE && EACH.getOrDefault(island, Set.of()).contains(name);
    }

    static Set<String> islands() { return Loaded.BUNDLED.keySet(); }
    static List<Place> on(String island) { return Loaded.BUNDLED.getOrDefault(island, List.of()); }

    private static Map<String, List<Place>> load() {
        var stream = Objects.requireNonNull(AreaPlaces.class.getResourceAsStream("/data/world/area_places.csv"));
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            return reader.lines().filter(line -> !line.startsWith("#")).skip(1).map(AreaPlaces::read)
                    .collect(Collectors.groupingBy(Place::island, LinkedHashMap::new, Collectors.toUnmodifiableList()));
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read area_places.csv", e);
        }
    }

    private static Place read(String line) {
        String[] fields = line.split(",", -1);
        var points = Arrays.stream(fields[3].split(";")).map(text -> {
            String[] at = text.split(" ");
            return new Point(Integer.parseInt(at[0]), Integer.parseInt(at[1]), Integer.parseInt(at[2]), "", true);
        }).toList();
        return new Place(fields[0], Kind.valueOf(fields[1].toUpperCase(Locale.ROOT)), fields[2],
                AreaAtlas.fold(fields[2]), points);
    }
}
