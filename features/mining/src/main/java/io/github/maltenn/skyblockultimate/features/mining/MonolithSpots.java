package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class MonolithSpots {
    /** A place where an egg can be. Bundled ones come with the mod, the others are the player's own finds. */
    record Spot(String place, Vec3 cell, boolean bundled) {}
    static final int LIMIT = 40;
    static final String HEADER = "island,place,x,y,z,source,note";
    static final String PATH = "/data/mining/monolith_spots.csv";
    /** RECORDED: our own run. OPEN_DATA: another project's file, named in the comment on top. */
    private static final Set<String> SOURCES = Set.of("RECORDED", "OPEN_DATA");
    /** A find this close to a bundled spot is that spot, seen for real: it takes its place. */
    private static final double SAME = 4;
    private static final List<Spot> BUNDLED = bundled();
    final List<Spot> spots = new ArrayList<>(BUNDLED);
    private final List<Spot> fresh = new ArrayList<>();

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
            if (f.length != 7 || !SOURCES.contains(f[5]) || !"dwarven_mines".equals(Islands.id(f[0]))) continue;
            Spot spot = parse(f[1], f[2], f[3], f[4], true);
            if (spot != null) result.add(spot);
        }
        return List.copyOf(result);
    }

    private static Spot parse(String place, String x, String y, String z, boolean bundled) {
        if (place.isBlank() || place.contains(";") || place.contains("|")) return null;
        try {
            return new Spot(place, new Vec3(Integer.parseInt(x), Integer.parseInt(y), Integer.parseInt(z)), bundled);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    MonolithSpots(String saved) {
        for (String row : saved.split(";")) {
            if (full()) break;
            String[] f = row.split("\\|", -1);
            if (f.length != 4) continue;
            Spot spot = parse(f[0], f[1], f[2], f[3], false);
            if (spot == null) continue;
            Spot known = at(spot.cell());
            if (known == null || known.bundled()) add(spot);
        }
    }

    String save() {
        StringJoiner rows = new StringJoiner(";");
        for (Spot s : spots) {
            if (s.bundled()) continue;
            Vec3 p = s.cell();
            rows.add(s.place() + "|" + (int) p.x() + "|" + (int) p.y() + "|" + (int) p.z());
        }
        return rows.toString();
    }

    boolean full() { return spots.stream().filter(s -> !s.bundled()).count() >= LIMIT; }

    private void add(Spot own) {
        spots.removeIf(s -> s.bundled() && s.cell().distanceTo(own.cell()) <= SAME);
        spots.add(own);
    }

    /** The finds since the last call, to save them. */
    List<Spot> takeFresh() {
        List<Spot> taken = List.copyOf(fresh);
        fresh.clear();
        return taken;
    }

    private Spot bundledNear(Vec3 p) {
        return spots.stream().filter(s -> s.bundled() && s.cell().distanceTo(p) <= SAME)
                .min(Comparator.comparingDouble(s -> s.cell().distanceTo(p))).orElse(null);
    }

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
        if (known != null && (!known.bundled() || known.cell().equals(p) || full())) return known;
        Spot bundled = bundledNear(p);
        if (bundled != null) return keep(new Spot(bundled.place(), p, false));
        String base = area.isBlank() ? "Your spot" : area.replace(';', ' ').replace('|', ' ');
        Set<String> names = new HashSet<>();
        for (Spot s : spots) names.add(s.place());
        String name = area.isBlank() ? base + " 1" : base;
        for (int n = 2; names.contains(name); n++) name = base + " " + n;
        return keep(new Spot(name, p, false));
    }

    private Spot keep(Spot spot) {
        if (full()) return spot;
        add(spot);
        fresh.add(spot);
        return spot;
    }
}
