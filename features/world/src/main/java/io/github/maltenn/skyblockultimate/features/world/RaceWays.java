package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Built-in routes for Dungeon Hub races, by the race's name in the timer. One way, without abilities or pearls. */
final class RaceWays {
    private static final String HEADER = "race,stop,x,y,z,source,note";
    private static final Set<String> SOURCES = Set.of("RECORDED", "SKYHANNI_REPO");
    static final Map<String, RouteBook.Route> BUNDLED = load();

    private RaceWays() {}

    private static Map<String, RouteBook.Route> load() {
        try (var input = RaceWays.class.getResourceAsStream("/data/world/dungeon_hub_races.csv")) {
            return input == null ? Map.of() : parse(new String(input.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            return Map.of();
        }
    }

    /** All or nothing: a route with a hole would lead past a jump. */
    static Map<String, RouteBook.Route> parse(String csv) {
        Map<String, List<RouteBook.Stop>> stops = new HashMap<>();
        try {
            for (String row : csv.lines().map(String::strip).toList()) {
                if (row.isEmpty() || row.startsWith("#") || row.equals(HEADER)) continue;
                String[] fields = row.split(",", 7);
                if (fields.length != 7 || !SOURCES.contains(fields[5])) return Map.of();
                String race = fields[0].replace('_', ' ').strip();
                var way = stops.computeIfAbsent(race, ignored -> new ArrayList<>());
                int number = Integer.parseInt(fields[1]);
                if (race.isEmpty() || number != way.size() + 1) return Map.of();
                var block = MirrorPoint.parse(fields[2] + "," + fields[3] + "," + fields[4]);
                way.add(new RouteBook.Stop(number,
                        new Waypoint(Races.group(title(race)) + " " + number, block.x(), block.y(), block.z(), -1)));
            }
        } catch (IllegalArgumentException invalid) {
            return Map.of();
        }
        Map<String, RouteBook.Route> routes = new HashMap<>();
        for (var entry : stops.entrySet()) {
            if (entry.getValue().size() < 2) return Map.of();
            String name = Races.group(title(entry.getKey()));
            routes.put(entry.getKey(), new RouteBook.Route(RouteBook.fold(name), name, List.copyOf(entry.getValue())));
        }
        return Map.copyOf(routes);
    }

    private static String title(String race) {
        var words = new ArrayList<String>();
        for (String word : race.split(" ")) words.add(word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1));
        return String.join(" ", words);
    }

    /** Null for a race we have no route for. */
    static RouteBook.Route of(String race) { return BUNDLED.get(race.toLowerCase(Locale.ROOT)); }
}
