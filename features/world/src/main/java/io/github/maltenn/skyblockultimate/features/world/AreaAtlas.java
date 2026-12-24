package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;

/** A bounded map of visited places. An inside sample remains a fallback if entrances go stale. */
final class AreaAtlas {
    record Point(int x, int y, int z, String from, boolean entrance) {
        double distance(Vec3 feet) {
            double dx = x + .5 - feet.x(), dy = y + .5 - feet.y(), dz = z + .5 - feet.z();
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }

        String encode() {
            return (entrance ? "e " : "i ") + x + " " + y + " " + z + (entrance ? " " + from : "");
        }

        boolean valid(String island) {
            return x >= -30000 && x <= 30000 && z >= -30000 && z <= 30000 && y >= -64 && y <= 319
                    && (from.isEmpty() || entrance && AreaSampler.allowed(island, from));
        }
    }

    private static final class Place {
        final List<Point> doors = new ArrayList<>();
        Point inside;

        boolean add(Point point) {
            if (!point.entrance) {
                if (inside != null) return false;
                inside = point;
                return true;
            }
            for (Point other : doors) if (gap(other, point) <= 144) return false;
            doors.add(point);
            if (doors.size() <= 6) return true;
            // Break closest-pair ties by retiring the older observation.
            int oldest = 0;
            double closest = Double.POSITIVE_INFINITY;
            for (int i = 0; i < doors.size(); i++) {
                for (int j = i + 1; j < doors.size(); j++) {
                    double d = gap(doors.get(i), doors.get(j));
                    if (d < closest) {
                        closest = d;
                        oldest = i;
                    }
                }
            }
            doors.remove(oldest);
            return true;
        }

        private static double gap(Point a, Point b) {
            double dx = a.x - b.x, dy = a.y - b.y, dz = a.z - b.z;
            return dx * dx + dy * dy + dz * dz;
        }
    }

    private final Map<String, Map<String, Place>> islands = new LinkedHashMap<>();
    /** Bundled entrances this player found wrong, by island and name. */
    private final Map<String, Set<Point>> aside = new LinkedHashMap<>();
    private int count;

    Collection<String> islands() { return islands.keySet(); }
    Collection<String> names(String island) { return islands.getOrDefault(island, Map.of()).keySet(); }

    boolean add(String island, String name, Point point) {
        if (!AreaSampler.allowed(island, name) || !point.valid(island)) return false;
        if (!names(island).contains(name)) {
            if (count >= 400 || names(island).size() >= 60) return false;
            islands.computeIfAbsent(island, ignored -> new LinkedHashMap<>()).put(name, new Place());
            count++;
        }
        return islands.get(island).get(name).add(point);
    }

    void forget(String island, String name) {
        var places = islands.get(island);
        if (places == null || places.remove(name) == null) return;
        count--;
        if (places.isEmpty()) islands.remove(island);
    }

    boolean remove(String island, String name, Point point) {
        Place place = islands.getOrDefault(island, Map.of()).get(name);
        if (place == null) return false;
        if (point.equals(place.inside)) place.inside = null;
        else if (!place.doors.remove(point)) return false;
        if (place.inside == null && place.doors.isEmpty()) forget(island, name);
        return true;
    }

    Set<Point> aside(String island, String name) { return aside.getOrDefault(island + "|" + name, Set.of()); }

    boolean setAside(String island, String name, Point point) {
        String key = island + "|" + name;
        if (name.isEmpty() || name.length() > 48 || !point.valid(island)) return false;
        if (!aside.containsKey(key) && aside.size() >= 200) return false;
        var points = aside.computeIfAbsent(key, ignored -> new LinkedHashSet<>());
        return points.size() < 20 && points.add(point);
    }

    /** Trusts the bundled entrances again. */
    boolean restore(String island, String name) { return aside.remove(island + "|" + name) != null; }

    /** The entrances, else the place inside. */
    List<Point> points(String island, String name) {
        Place place = islands.getOrDefault(island, Map.of()).get(name);
        return place == null ? List.of() : place.doors.isEmpty() ? List.of(place.inside) : List.copyOf(place.doors);
    }

    Point nearest(String island, String name, Vec3 feet) {
        Place place = islands.getOrDefault(island, Map.of()).get(name);
        if (place == null) return null;
        Point best = null;
        double min = Double.POSITIVE_INFINITY;
        for (Point point : place.doors) {
            double d = point.distance(feet);
            if (d < min) {
                best = point;
                min = d;
            }
        }
        return best == null ? place.inside : best;
    }

    static String fold(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }

    List<String> find(String island, String text) {
        String key = fold(text);
        var matches = new ArrayList<String>();
        int best = 3;
        for (String name : names(island)) {
            String candidate = fold(name);
            if (!candidate.contains(key)) continue;
            int rank = candidate.equals(key) ? 0 : candidate.startsWith(key) ? 1 : 2;
            if (rank < best) matches.clear();
            if (rank <= best) {
                matches.add(name);
                best = rank;
            }
        }
        return matches;
    }

    String encode() {
        var lines = new StringJoiner("\n");
        islands.forEach((id, places) -> places.forEach((name, place) -> {
            var doors = new StringJoiner(";");
            for (Point p : place.doors) doors.add(p.encode());
            lines.add(id + "|" + name + "|" + doors + "|" + (place.inside == null ? "" : place.inside.encode()));
        }));
        aside.forEach((key, points) -> {
            var places = new StringJoiner(";");
            for (Point p : points) places.add(p.encode());
            lines.add(key + "|" + places);
        });
        return lines.toString();
    }

    static AreaAtlas decode(String text) {
        var atlas = new AreaAtlas();
        text.lines().forEach(line -> {
            String[] fields = line.split("\\|", -1);
            if (fields.length < 3 || fields.length > 4 || !fields[0].matches("[a-z0-9_]+")) return;
            var points = new ArrayList<Point>();
            try {
                if (!fields[2].isEmpty()) {
                    for (String door : fields[2].split(";", -1)) points.add(parse(door, true));
                }
                if (fields.length == 3) {
                    for (Point p : points) atlas.setAside(fields[0], fields[1], p);
                    return;
                }
                if (!fields[3].isEmpty()) points.add(parse(fields[3], false));
            } catch (IllegalArgumentException damaged) {
                return;
            }
            for (Point p : points) atlas.add(fields[0], fields[1], p);
        });
        return atlas;
    }

    private static Point parse(String text, boolean entrance) {
        String[] parts = text.split(" ", 5);
        if (parts.length < 4 || !parts[0].equals(entrance ? "e" : "i") || !entrance && parts.length != 4)
            throw new IllegalArgumentException();
        return new Point(Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), Integer.parseInt(parts[3]),
                parts.length == 5 ? parts[4] : "", entrance);
    }
}
