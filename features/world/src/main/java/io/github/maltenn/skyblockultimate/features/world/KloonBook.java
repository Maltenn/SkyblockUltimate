package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;

final class KloonBook {
    private static final class Bundled {
        static final Map<KloonColor, Vec3> POINTS = load();

        private static Map<KloonColor, Vec3> load() {
            var stream = KloonBook.class.getResourceAsStream("/data/world/kloon_terminals.csv");
            if (stream == null) return Map.of();
            try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                return csv(reader.lines().toList());
            } catch (IOException | java.io.UncheckedIOException ignored) {
                return Map.of();
            }
        }
    }

    private final Map<String, Set<KloonColor>> profiles = new LinkedHashMap<>();
    private final Map<KloonColor, Vec3> learned = new EnumMap<>(KloonColor.class);
    private final Map<KloonColor, Vec3> file;

    KloonBook(String done, String captures) {
        this(done, captures, Bundled.POINTS);
    }

    KloonBook(String done, String captures, Map<KloonColor, Vec3> file) {
        this.file = file;
        for (String entry : done.split("\\|")) {
            String[] parts = entry.split("=", -1);
            if (parts.length != 2 || parts[0].contains(",")) continue;
            for (String name : parts[1].split(",")) {
                var color = KloonColor.parse(name);
                if (color != null) finish(parts[0], color);
            }
        }
        for (String entry : captures.split(";")) {
            String[] parts = entry.split("@", -1);
            if (parts.length == 2) put(learned, parts[0], parts[1].split(",", -1));
        }
    }

    static Map<KloonColor, Vec3> csv(Iterable<String> lines) {
        var points = new EnumMap<KloonColor, Vec3>(KloonColor.class);
        for (String line : lines) {
            if (line.isBlank() || line.startsWith("#")) continue;
            String[] fields = line.split(",", 6);
            if (fields.length == 6 && ("WIKI".equals(fields[4]) || "RECORDED".equals(fields[4])))
                put(points, fields[0], new String[]{fields[1], fields[2], fields[3]});
        }
        return Map.copyOf(points);
    }

    private static void put(Map<KloonColor, Vec3> points, String name, String[] xyz) {
        var color = KloonColor.parse(name);
        if (color == null || xyz.length != 3) return;
        try {
            var point = new Vec3(Double.parseDouble(xyz[0]), Double.parseDouble(xyz[1]), Double.parseDouble(xyz[2]));
            if (valid(point)) points.putIfAbsent(color, point);
        } catch (NumberFormatException ignored) {
            // One bad entry must not discard the other terminals.
        }
    }

    private static boolean valid(Vec3 point) {
        return Double.isFinite(point.x()) && Double.isFinite(point.y()) && Double.isFinite(point.z());
    }

    Set<KloonColor> done(String profile) {
        return profiles.getOrDefault(profile, Set.of());
    }

    boolean finish(String profile, KloonColor color) {
        return profiles.computeIfAbsent(profile, ignored -> EnumSet.noneOf(KloonColor.class)).add(color);
    }

    String encodeDone() {
        var result = new StringJoiner("|");
        profiles.forEach((id, colors) -> {
            var names = new StringJoiner(",");
            colors.forEach(c -> names.add(c.name()));
            result.add(id + "=" + names);
        });
        return result.toString();
    }

    Vec3 position(KloonColor color) {
        return file.getOrDefault(color, learned.get(color));
    }

    boolean learn(KloonColor color, Vec3 feet, String area) {
        if (feet == null || !valid(feet) || position(color) != null
                || !area.isBlank() && !area.equals("West Village")) return false;
        learned.put(color, new Vec3(tenth(feet.x()), tenth(feet.y()), tenth(feet.z())));
        return true;
    }

    private static double tenth(double value) {
        return Math.round(value * 10) / 10.0;
    }

    String encodeLearned() {
        var result = new StringJoiner(";");
        learned.forEach((color, p) -> result.add(color + "@" + p.x() + "," + p.y() + "," + p.z()));
        return result.toString();
    }

    KloonColor nearest(Vec3 feet, Set<KloonColor> excluded, double range) {
        if (feet == null) return null;
        KloonColor best = null;
        for (int i = 0; i < KloonColor.ALL.size(); i++) {
            var color = KloonColor.ALL.get(i);
            var point = position(color);
            if (point == null || excluded.contains(color)) continue;
            double distance = feet.distanceTo(point);
            if (distance <= range && (best == null || distance < range)) {
                best = color;
                range = distance;
            }
        }
        return best;
    }
}
