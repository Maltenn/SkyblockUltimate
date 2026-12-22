package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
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

    static EggSpots load(String setting, String marks) {
        EggSpots result = new EggSpots();
        try (var stream = EggSpots.class.getResourceAsStream("/data/world/hoppity_eggs.csv")) {
            for (String line : new String(Objects.requireNonNull(stream).readAllBytes(), StandardCharsets.UTF_8)
                    .lines().toList()) {
                if (line.startsWith("#") || line.startsWith("island,") || line.isBlank()) continue;
                String[] f = line.split(",", 7);
                if (!f[2].isBlank()) result.read(String.join(",", f[0], f[2], f[3], f[4], f[1]));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        result.read(setting);
        if (!marks.isBlank()) result.visited.addAll(List.of(marks.split(";")));
        return result;
    }

    private void read(String text) {
        int index = 0;
        for (String line : text.lines().toList()) {
            index++;
            if (line.isBlank()) continue;
            String[] f = line.strip().split(",", 5);
            try {
                if (f.length != 5 || !f[0].matches("[a-z0-9_]+")) throw new IllegalArgumentException();
                boolean approx = f[4].startsWith("~");
                Spot spot = new Spot(f[0], Integer.parseInt(f[1]), Integer.parseInt(f[2]),
                        Integer.parseInt(f[3]), approx ? f[4].substring(1) : f[4], approx);
                if (near(spot) == null) spots.add(spot);
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Egg spots line " + index + ": expected island,x,y,z,name", e);
            }
        }
    }

    private Spot near(Spot s) {
        return spots.stream().filter(p -> p.island.equals(s.island) && p.point().distanceTo(s.point()) <= 3)
                .min(Comparator.comparingDouble(p -> p.point().distanceTo(s.point()))).orElse(null);
    }

    Change learn(Spot s) {
        Spot old = near(s);
        boolean first = old == null || !found(old);
        if (old == null) spots.add(s);
        else {
            Spot pos = old.approximate && !s.approximate ? s : old;
            s = new Spot(pos.island, pos.x, pos.y, pos.z, s.name.isBlank() ? old.name : s.name, pos.approximate);
            spots.set(spots.indexOf(old), s);
            visited.remove(old.key());
        }
        visited.add(s.key());
        return new Change(s, old == null, first);
    }

    boolean found(Spot s) {
        if (visited.contains(s.key())) return true;
        // Another profile may have refined the approximate position.
        for (String key : visited) {
            if (!key.startsWith(s.island + ",")) continue;
            String[] p = key.split(",");
            if (p.length == 4 && s.point().distanceTo(new Vec3(Integer.parseInt(p[1]),
                    Integer.parseInt(p[2]), Integer.parseInt(p[3]))) <= 3) return true;
        }
        return false;
    }

    List<Spot> here(String island) { return spots.stream().filter(s -> s.island.equals(island)).toList(); }
    Map<String, Long> counts() {
        return spots.stream().collect(Collectors.groupingBy(Spot::island, TreeMap::new, Collectors.counting()));
    }
    String marks() { return String.join(";", visited); }
    String export() { return spots.stream().map(Spot::line).collect(Collectors.joining("\n")); }
}
