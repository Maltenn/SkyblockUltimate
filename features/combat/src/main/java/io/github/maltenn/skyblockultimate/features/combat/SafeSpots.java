package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

record SafeSpots(List<Spot> spots, int skipped) {
    record Spot(Vec3 block, String label, String tier, boolean uncertain) {}

    static SafeSpots bundled() {
        try (var in = SafeSpots.class.getResourceAsStream("/data/combat/kuudra_spots.csv")) {
            if (in != null) return parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // Personal spots remain available.
        }
        return new SafeSpots(List.of(), 1);
    }

    static SafeSpots parse(String csv) {
        var rows = new ArrayList<Spot>();
        int skipped = 0;
        for (var line : csv.lines().map(String::strip).toList()) {
            if (line.isEmpty() || line.startsWith("#") || line.equals("kind,x,y,z,label,tier,status")) continue;
            var f = line.split(",", -1);
            if (f.length != 7 || !f[0].equals("safe") || f[4].isBlank()
                    || !(f[5].isEmpty() || f[5].matches("[1-5]"))
                    || !(f[6].equals("unverified") || f[6].equals("recorded"))) {
                skipped++;
                continue;
            }
            try {
                rows.add(new Spot(block(f, 1), label(f[4]), f[5], f[6].equals("unverified")));
            } catch (NumberFormatException bad) {
                skipped++;
            }
        }
        return new SafeSpots(List.copyOf(rows), skipped);
    }

    private static Vec3 block(String[] fields, int i) {
        return new Vec3(Integer.parseInt(fields[i]), Integer.parseInt(fields[i + 1]), Integer.parseInt(fields[i + 2]));
    }

    private static String label(String text) {
        String clean = text.replace(';', ' ').strip();
        return clean.isEmpty() ? "Safe" : clean.substring(0, Math.min(16, clean.length()));
    }

    static List<Spot> own(String text) {
        var result = new ArrayList<Spot>();
        for (String entry : text.split(";")) {
            var f = entry.strip().split("\\s+", 4);
            if (f.length < 3) continue;
            try {
                result.add(new Spot(block(f, 0), f.length == 4 ? label(f[3]) : "Safe", "", false));
                if (result.size() == 16) break;
            } catch (NumberFormatException ignored) {
                // An unfinished entry does not hide other spots.
            }
        }
        return List.copyOf(result);
    }

    static String add(String text, Vec3 feet, String name) {
        if (own(text).size() >= 16) return text;
        return (text.isBlank() ? "" : text + "; ") + (int) Math.floor(feet.x()) + " " + (int) Math.floor(feet.y())
                + " " + (int) Math.floor(feet.z()) + " " + label(name);
    }
}
