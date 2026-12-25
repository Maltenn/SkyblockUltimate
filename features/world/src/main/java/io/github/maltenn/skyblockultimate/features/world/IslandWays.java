package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.features.world.AreaAtlas.Point;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** The way on foot from the Hub to each island: its launch pad, portal or person, and what opens it. */
final class IslandWays {
    /**
     * @param before the island this starts on
     * @param skill the skill asked for, or empty
     * @param other what else it asks for, or empty
     */
    record Way(String island, String before, String label, Point at, String skill, int level, String other) {
        /** {@code needs Combat 12, you have 9}, or empty when nothing is asked or the player is known to have it all. */
        String needs(Map<String, Integer> skills) {
            Integer have = skills.get(skill);
            String gate = skill.isEmpty() || have != null && have >= level ? ""
                    : skill + " " + level + (have == null ? "" : ", you have " + have);
            if (gate.isEmpty() && other.isEmpty()) return "";
            return "needs " + gate + (gate.isEmpty() || other.isEmpty() ? "" : " and ") + other;
        }
    }

    /** Whether a skill we know is too low for this step. */
    static boolean lacks(Way way, Map<String, Integer> skills) {
        Integer have = skills.get(way.skill());
        return have != null && have < way.level();
    }

    private static final class Loaded {
        private static final Map<String, Way> BUNDLED = load();
    }

    private IslandWays() {}

    static Iterable<Way> all() { return Loaded.BUNDLED.values(); }

    /** The steps from the Hub, or nothing for an island without a way we know. */
    static List<Way> to(String island) {
        var steps = new ArrayList<Way>();
        for (Way way = Loaded.BUNDLED.get(island); way != null; way = Loaded.BUNDLED.get(way.before)) steps.addFirst(way);
        return steps;
    }

    /** The place of a step by the name its line has. */
    static List<Point> points(String before, String label) {
        for (Way way : Loaded.BUNDLED.values())
            if (way.before.equals(before) && way.label.equals(label)) return List.of(way.at);
        return List.of();
    }

    private static Map<String, Way> load() {
        var stream = Objects.requireNonNull(IslandWays.class.getResourceAsStream("/data/world/island_ways.csv"));
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            var ways = new HashMap<String, Way>();
            reader.lines().filter(line -> !line.startsWith("#")).skip(1).forEach(line -> {
                String[] fields = line.split(",", -1);
                String[] at = fields[3].split(" ");
                ways.put(fields[0], new Way(fields[0], fields[1], fields[2], new Point(Integer.parseInt(at[0]),
                        Integer.parseInt(at[1]), Integer.parseInt(at[2]), "", true), fields[4],
                        fields[5].isEmpty() ? 0 : Integer.parseInt(fields[5]), fields[6]));
            });
            return Map.copyOf(ways);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read island_ways.csv", e);
        }
    }
}
