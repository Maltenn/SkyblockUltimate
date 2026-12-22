package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class MonolithSpots {
    record Spot(String place, Vec3 cell) {}
    static final int LIMIT = 40;
    static final String HEADER = "island,place,x,y,z,source,note";
    static final String PATH = "/data/mining/monolith_spots.csv";
    private static final List<Spot> BUNDLED = bundled();
    final List<Spot> spots = new ArrayList<>(BUNDLED);

    private static List<Spot> bundled() {
        try (var input = MonolithSpots.class.getResourceAsStream(PATH)) {
            if (input == null) return List.of();
            return load(new String(input.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            return List.of();
        }
    }

    static List<Spot> load(String csv) {
        List<Spot> result = new ArrayList<>();
        var rows = csv.lines().filter(line -> !line.startsWith("#") && !line.isBlank()).iterator();
        if (!rows.hasNext() || !HEADER.equals(rows.next())) return List.of();
        while (rows.hasNext()) {
            String[] f = rows.next().split(",", 7);
            if (f.length != 7 || f[5].isBlank() || !"dwarven_mines".equals(Islands.id(f[0]))) continue;
            Spot spot = parse(f[1], f[2], f[3], f[4]);
            if (spot != null) result.add(spot);
        }
        return List.copyOf(result);
    }

    private static Spot parse(String place, String x, String y, String z) {
        if (place.isBlank() || place.contains(";") || place.contains("|")) return null;
        try {
            return new Spot(place, new Vec3(Integer.parseInt(x), Integer.parseInt(y), Integer.parseInt(z)));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    MonolithSpots(String saved) {
        for (String row : saved.split(";")) {
            if (full()) break;
            String[] f = row.split("\\|", -1);
            if (f.length != 4) continue;
            Spot spot = parse(f[0], f[1], f[2], f[3]);
            if (spot != null && at(spot.cell()) == null) spots.add(spot);
        }
    }

    String save() {
        StringJoiner rows = new StringJoiner(";");
        for (Spot s : spots.subList(BUNDLED.size(), spots.size())) {
            Vec3 p = s.cell();
            rows.add(s.place() + "|" + (int) p.x() + "|" + (int) p.y() + "|" + (int) p.z());
        }
        return rows.toString();
    }

    boolean full() { return spots.size() - BUNDLED.size() >= LIMIT; }

    Spot at(Vec3 p) {
        Spot best = null;
        for (Spot s : spots) {
            Vec3 q = s.cell();
            if (Math.abs(q.x() - p.x()) <= 2 && Math.abs(q.y() - p.y()) <= 2 && Math.abs(q.z() - p.z()) <= 2
                    && (best == null || q.distanceTo(p) < best.cell().distanceTo(p))) best = s;
        }
        return best;
    }

    Spot learn(Vec3 p, String area) {
        Spot known = at(p);
        if (known != null) return known;
        String base = area.isBlank() ? "Your spot" : area.replace(';', ' ').replace('|', ' ');
        Set<String> names = new HashSet<>();
        for (Spot s : spots) names.add(s.place());
        String name = area.isBlank() ? base + " 1" : base;
        for (int n = 2; names.contains(name); n++) name = base + " " + n;
        Spot spot = new Spot(name, p);
        if (!full()) spots.add(spot);
        return spot;
    }
}
