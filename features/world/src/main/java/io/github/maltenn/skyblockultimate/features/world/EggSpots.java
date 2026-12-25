package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Shared coordinates. Each profile stores only the positions it has visited. */
final class EggSpots {
    record Spot(String island, int x, int y, int z, String name, boolean approximate) {
        Vec3 point() { return new Vec3(x, y, z); }
        String key() { return island + "," + x + "," + y + "," + z; }
        String line() { return key() + "," + (approximate ? "~" : "") + name; }
    }
    record Change(Spot spot, boolean added, boolean firstVisit) {}
    private final List<Spot> spots = new ArrayList<>();
    private final Set<String> visited = new TreeSet<>();
    /** {@link #visited} by island, or null after a change. */
    private Map<String, List<Vec3>> visitedPlaces;

    /** {@link #counts()}, or null after a change. */
    private Map<String, String> counted;

    private static final Pattern ISLAND = Pattern.compile("[a-z0-9_]+");

    /** Parsed once. A warp restarts the feature, and every restart loads. */
    private static final class Bundled {
        static final List<Spot> SPOTS = read();
        static final Set<Spot> SET = Set.copyOf(SPOTS);

        private static List<Spot> read() {
            try (var stream = EggSpots.class.getResourceAsStream("/data/world/hoppity_eggs.csv")) {
                return stream == null ? List.of() : parse(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
            } catch (IOException unreadable) {
                return List.of();
            }
        }
    }

    static List<Spot> bundled() { return Bundled.SPOTS; }

    /** One bad row empties the list: learned spots work without it. */
    static List<Spot> parse(String csv) {
        List<Spot> rows = new ArrayList<>();
        try {
            for (String line : csv.lines().toList()) {
                if (line.startsWith("#") || line.startsWith("island,") || line.isBlank()) continue;
                String[] f = line.split(",", 7);
                if (f.length != 7 || f[5].isBlank() || !ISLAND.matcher(f[0]).matches()) return List.of();
                rows.add(new Spot(f[0], Integer.parseInt(f[2]), Integer.parseInt(f[3]), Integer.parseInt(f[4]), f[1], false));
            }
        } catch (NumberFormatException malformed) {
            return List.of();
        }
        return List.copyOf(rows);
    }

    static EggSpots load(String setting, String marks) {
        EggSpots result = new EggSpots();
        if (!marks.isBlank()) result.visited.addAll(List.of(marks.split(";")));
        result.read(setting);
        result.addBundled();
        return result;
    }

    /** An own exact find replaces the bundled place beside it. An approximate one only marks it, with the player's note. */
    private void addBundled() {
        List<Spot> places = new ArrayList<>(Bundled.SPOTS);
        for (Spot own : List.copyOf(spots)) {
            Spot place = near(own, Bundled.SPOTS);
            if (place == null) continue;
            spots.remove(own);
            int index = Bundled.SPOTS.indexOf(place);
            Spot now = places.get(index);
            Spot at = own.approximate ? now : own;
            String name = own.name.isBlank() ? now.name : own.name;
            Spot merged = new Spot(at.island, at.x, at.y, at.z, name, false);
            places.set(index, merged);
            if (visited.contains(own.key())) visited.add(merged.key());
            if (visited.contains(now.key())) visited.add(merged.key());
        }
        // Another profile's find dropped its own row of this one. What this profile stood at still counts.
        var stood = places(visited);
        for (Spot own : spots) stood.getOrDefault(own.island, new ArrayList<>()).remove(own.point());
        for (int i = 0; !stood.isEmpty() && i < places.size(); i++) {
            Spot place = Bundled.SPOTS.get(i);
            var near = stood.get(place.island);
            if (near == null) continue;
            Vec3 point = place.point();
            for (Vec3 at : near) {
                if (at.distanceTo(point) > 6) continue;
                visited.add(places.get(i).key());
                break;
            }
        }
        spots.addAll(places);
    }

    private void read(String text) {
        int index = 0;
        for (String line : text.lines().toList()) {
            index++;
            if (line.isBlank()) continue;
            String[] f = line.strip().split(",", 5);
            try {
                if (f.length != 5 || !ISLAND.matcher(f[0]).matches()) throw new IllegalArgumentException();
                boolean approx = f[4].startsWith("~");
                Spot spot = new Spot(f[0], Integer.parseInt(f[1]), Integer.parseInt(f[2]),
                        Integer.parseInt(f[3]), approx ? f[4].substring(1) : f[4], approx);
                if (near(spot, spots) == null) spots.add(spot);
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Egg spots line " + index + ": expected island,x,y,z,name", e);
            }
        }
    }

    /** Three blocks, or six from where a player stood to a known egg: an arm's reach. Bundled places are further apart. */
    private static Spot near(Spot s, List<Spot> among) {
        Spot nearest = null;
        double best = Double.POSITIVE_INFINITY;
        for (Spot p : among) {
            if (!p.island.equals(s.island)) continue;
            double x = (double) p.x - s.x, y = (double) p.y - s.y, z = (double) p.z - s.z;
            double d = x * x + y * y + z * z;
            if (d < best && d <= (s.approximate && !p.approximate ? 36 : 9)) {
                best = d;
                nearest = p;
            }
        }
        return nearest;
    }

    Change learn(Spot s) {
        Spot old = near(s, spots);
        boolean first = old == null || !found(old);
        if (old == null) spots.add(s);
        else {
            Spot pos = !s.approximate && (old.approximate || Bundled.SET.contains(old)) ? s : old;
            s = new Spot(pos.island, pos.x, pos.y, pos.z, s.name.isBlank() ? old.name : s.name, pos.approximate);
            spots.set(spots.indexOf(old), s);
            visited.remove(old.key());
        }
        visited.add(s.key());
        visitedPlaces = null;
        counted = null;
        return new Change(s, old == null, first);
    }

    boolean found(Spot s) {
        // By distance and not by key: another profile may have refined the approximate position.
        if (visitedPlaces == null) visitedPlaces = places(visited);
        for (Vec3 place : visitedPlaces.getOrDefault(s.island, List.of()))
            if (s.point().distanceTo(place) <= 3) return true;
        return false;
    }

    private static Map<String, List<Vec3>> places(Set<String> keys) {
        Map<String, List<Vec3>> result = new HashMap<>();
        for (String key : keys) {
            String[] p = key.split(",");
            if (p.length == 4) result.computeIfAbsent(p[0], ignored -> new ArrayList<>())
                    .add(new Vec3(Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3])));
        }
        return result;
    }

    List<Spot> here(String island) { return spots.stream().filter(s -> s.island.equals(island)).toList(); }

    /** Found out of known, for islands with a find. */
    Map<String, String> counts() {
        if (counted != null) return counted;
        Map<String, long[]> counts = new TreeMap<>();
        for (Spot spot : spots) {
            long[] count = counts.computeIfAbsent(spot.island, ignored -> new long[2]);
            if (found(spot)) count[0]++;
            count[1]++;
        }
        Map<String, String> result = new TreeMap<>();
        counts.forEach((island, count) -> {
            if (count[0] > 0) result.put(island, count[0] + "/" + count[1]);
        });
        return counted = Collections.unmodifiableMap(result);
    }
    String marks() { return String.join(";", visited); }
    /** Only the player's own: a bundled place stays free to be corrected. */
    String export() { return spots.stream().filter(s -> !Bundled.SET.contains(s)).map(Spot::line).collect(Collectors.joining("\n")); }
}
