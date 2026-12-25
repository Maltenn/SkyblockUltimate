package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Ground;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import io.github.maltenn.skyblockultimate.features.world.AreaAtlas.Point;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Zones of the Rift that let nobody in below some Rift Time. The times are from the wikis and not observed, so every text
 * says "about", and the player can correct them. The Colosseum has none here: its 15:00 stands in one place only and is
 * just what the zones before it add up to, and a wrong "no" costs more than none.
 */
final class RiftGates {
    /** @param inside other sidebar names in it @param before zones the player has passed when they are in this one */
    private record Zone(String name, Set<String> inside, List<String> before) {}

    /** @param metres how far it is on foot to the entrance */
    record Gate(String zone, long seconds, double metres) {}

    static final String TIMES = "Black Lagoon 4:00, West Village 3:00, Mirrorverse 3:30, Village Plaza 8:00, Living Cave 5:00, Mountaintop 9:00";
    /** The setting's own form, not game text. */
    private static final Pattern ENTRY = Pattern.compile("(?<zone>\\D+?)\\s+(?<minutes>\\d{1,3}):(?<seconds>[0-5]\\d)");
    /** Blocks beside a way that are still on it: entrances and mapped ways are the same places. */
    private static final double ON = 3;
    /** A pad is quick, however far it throws. */
    private static final double LEAP = 10;

    private static final List<Zone> ZONES = List.of(
            new Zone("Black Lagoon", Set.of("Lagoon Cave", "Lagoon Hut", "Leeches Lair"), List.of()),
            new Zone("West Village", Set.of("Infested House", "Cake House"), List.of("Black Lagoon")),
            new Zone("Mirrorverse", Set.of(), List.of("West Village")),
            new Zone("Village Plaza", Set.of("Murder House", "Lonely Terrace", "Half-Eaten Cave", "Barry Center", "Empty Bank",
                    "Barrier Street", "Taylor's"), List.of("West Village")),
            new Zone("Living Cave", Set.of("Living Stillness"), List.of("Village Plaza")),
            new Zone("Colosseum", Set.of(), List.of("Village Plaza")),
            new Zone("Stillgore Château", Set.of("Oubliette"), List.of("Village Plaza")),
            new Zone("Mountaintop", Set.of("The Mountaintop", "Continuum", "Trial Grounds", "Time-Torn Isles", "Wizardman Bureau",
                    "Wizard Brawl", "Walk of Fame", "Time Chamber"), List.of("Village Plaza")));

    private final Map<String, Long> times = new HashMap<>();

    /** Entries like {@code West Village 3:00}, separated by commas. What cannot be read is left out. */
    RiftGates(String text) {
        for (String entry : text.split(",")) {
            var match = ENTRY.matcher(entry.strip());
            if (!match.matches()) continue;
            zone(match.group("zone")).ifPresent(zone -> times.put(zone,
                    60 * Long.parseLong(match.group("minutes")) + Long.parseLong(match.group("seconds"))));
        }
    }

    /** The zone a sidebar name belongs to. */
    static Optional<String> zone(String area) {
        String key = AreaAtlas.fold(area);
        for (Zone zone : ZONES) {
            if (AreaAtlas.fold(zone.name).equals(key) || zone.inside.stream().anyMatch(in -> AreaAtlas.fold(in).equals(key)))
                return Optional.of(zone.name);
        }
        return Optional.empty();
    }

    /** This zone and all on the way to it: their minimum is behind the player. */
    static Set<String> passed(String zone) {
        var all = new LinkedHashSet<String>();
        for (Zone each : ZONES) if (each.name.equals(zone)) {
            all.add(zone);
            each.before.forEach(before -> all.addAll(passed(before)));
        }
        return all;
    }

    static List<Point> entrances(String zone) {
        return AreaPlaces.on("the_rift").stream().filter(p -> p.kind() == AreaPlaces.Kind.AREA && p.name().equals(zone))
                .flatMap(p -> p.points().stream()).toList();
    }

    long seconds(String zone) { return times.getOrDefault(zone, 0L); }

    /** The gates a way leads through, without those the player is past, the first one first. */
    List<Gate> along(Vec3 feet, Route way, Set<String> past) {
        if (way.isEmpty()) return List.of();
        var points = way.points();
        return times.keySet().stream().filter(zone -> !past.contains(zone)).flatMap(zone -> {
            var entrances = entrances(zone);
            double walked = points.getFirst().distanceTo(feet);
            for (int i = 0; i < points.size(); i++) {
                Vec3 to = points.get(i), from = i == 0 ? to : points.get(i - 1);
                boolean leap = way.ground().get(i) == Ground.LEAP;
                if (i > 0) walked += leap ? LEAP : to.distanceTo(from);
                Vec3 start = leap ? to : from;
                if (entrances.stream().anyMatch(e -> beside(start, to, e) <= ON)) return Optional.of(new Gate(zone, seconds(zone), walked)).stream();
            }
            return Optional.<Gate>empty().stream();
        }).sorted((a, b) -> Double.compare(a.metres, b.metres)).toList();
    }

    private static double beside(Vec3 a, Vec3 b, Point p) {
        double x = p.x() + .5, y = p.y(), z = p.z() + .5;
        double dx = b.x() - a.x(), dy = b.y() - a.y(), dz = b.z() - a.z();
        double length = dx * dx + dy * dy + dz * dz;
        double t = length == 0 ? 0 : Math.clamp(((x - a.x()) * dx + (y - a.y()) * dy + (z - a.z()) * dz) / length, 0, 1);
        return new Vec3(a.x() + t * dx, a.y() + t * dy, a.z() + t * dz).distanceTo(new Vec3(x, y, z));
    }
}
