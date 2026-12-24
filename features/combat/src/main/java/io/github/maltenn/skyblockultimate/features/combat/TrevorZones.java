package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class TrevorZones {
    static final List<String> NAMES = List.of("Oasis", "Mushroom Gorge", "Overgrown Mushroom Cave",
            "Desert Settlement", "Glowing Mushroom Cave", "Desert Mountain");

    private record Mean(Vec3 point, int count) {}
    private final Map<String, Mean> learned = new LinkedHashMap<>();
    private final Map<String, Vec3> bundled;

    private static class Defaults {
        static final Map<String, Vec3> ROWS = load();
        private static Map<String, Vec3> load() {
            var rows = new HashMap<String, Vec3>();
            try (var in = TrevorZones.class.getResourceAsStream("/data/combat/trevor_zones.csv")) {
                if (in == null) return Map.of();
                var reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                for (String line; (line = reader.readLine()) != null;) {
                    String[] row = line.split(",", 6);
                    if (row.length == 6 && NAMES.contains(row[0]) && RescuePlaces.OPEN_SOURCES.contains(row[4])) {
                        // The middle of the block, like the feet of a player who teaches a place.
                        rows.put(row[0], point(row).add(.5, 0, .5));
                    }
                }
            } catch (IOException | NumberFormatException ignored) {
                return Map.of();
            }
            return Map.copyOf(rows);
        }
    }

    TrevorZones(String saved) {
        this(saved, Defaults.ROWS);
    }

    TrevorZones(String saved, Map<String, Vec3> bundled) {
        this.bundled = bundled;
        if (saved.isBlank()) return;
        try {
            for (String item : saved.split(";", -1)) {
                String[] parts = item.split("=", -1);
                if (parts.length != 2 || !NAMES.contains(parts[0])) throw new IllegalArgumentException();
                String[] row = item.replace('=', ',').split(",", -1);
                if (row.length != 5 || learned.containsKey(row[0])) throw new IllegalArgumentException();
                int count = Integer.parseInt(row[4]);
                if (count < 1 || count > 200) throw new IllegalArgumentException();
                learned.put(row[0], new Mean(point(row), count));
            }
        } catch (IllegalArgumentException ignored) {
            forget();
        }
    }

    private static Vec3 point(String[] row) {
        return new Vec3(Integer.parseInt(row[1]), Integer.parseInt(row[2]), Integer.parseInt(row[3]));
    }

    Vec3 anchor(String zone, boolean useBundled) {
        Mean mean = learned.get(zone);
        return mean == null ? (useBundled ? bundled.get(zone) : null) : mean.point;
    }

    boolean sample(String zone, Vec3 feet) {
        if (!NAMES.contains(zone)) return false;
        Mean old = learned.get(zone);
        if (old == null) {
            learned.put(zone, new Mean(feet, 1));
        } else {
            if (old.count >= 200) return false;
            int n = old.count + 1;
            Vec3 p = old.point;
            learned.put(zone, new Mean(p.add((feet.x() - p.x()) / n, (feet.y() - p.y()) / n,
                    (feet.z() - p.z()) / n), n));
        }
        return true;
    }

    void forget() {
        learned.clear();
    }

    String save() {
        var out = new StringJoiner(";");
        learned.forEach((name, mean) -> {
            Vec3 p = mean.point;
            out.add(name + "=" + Math.round(p.x()) + "," + Math.round(p.y()) + "," + Math.round(p.z()) + "," + mean.count);
        });
        return out.toString();
    }
}
