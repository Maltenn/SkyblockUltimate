package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.mining.CommissionTargets.Target;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

final class CommissionPlaces {
    /** OPEN_DATA: another project's file, named in the comment on top of the table. */
    enum Source {
        SEED, DERIVED, OPEN_DATA, LEARNED, PLAYER;

        /** Found or set by the player, not shipped with the mod. */
        boolean own() { return this == LEARNED || this == PLAYER; }
    }
    record Spot(Vec3 pos, Source source) {}
    private record Mean(Vec3 pos, int samples) {}

    // All name associations are unverified until recorded, including the area prefixes.
    private static final Map<String, String> ZONES = Map.of(
            " automaton ", "Precursor Remnants", " sludge ", "Jungle", " thyst ", "Jungle",
            " team treasurite ", "Mithril Deposits", " corleone ", "Mithril Deposits",
            " goblin ", "Goblin Holdout", " yog ", "Magma Fields");
    private static final List<String> GEMS = List.of("Aquamarine", "Citrine", "Onyx", "Peridot",
            "Glacite", "Tungsten", "Umber");

    static Optional<String> gem(String commission) {
        var match = MiningPatterns.COLLECTOR.compiled().matcher(commission.strip());
        if (!match.matches()) return Optional.empty();
        return GEMS.stream().filter(g -> g.equalsIgnoreCase(match.group("ore"))).findFirst();
    }

    static Optional<String> placeFor(Target target, String island) {
        String name = target.commission().toLowerCase(Locale.ROOT);
        if (name.contains("raid") || name.contains("raffle")) return Optional.empty();
        // A Golden or Diamond Goblin comes to whoever mines, wherever that is.
        if (name.contains("elusive goblin") || name.contains("golden goblin")) return Optional.empty();
        if (island.equals(MiningTab.CRYSTAL_HOLLOWS)) {
            // Match whole words so Amethyst Collector never becomes a Thyst commission.
            String words = " " + name + " ";
            for (var zone : ZONES.entrySet()) {
                if (words.contains(zone.getKey())) return Optional.of(zone.getValue());
            }
            return Optional.empty();
        }
        if (!island.equals(MiningTab.DWARVEN_MINES)) return Optional.empty();
        if (!target.area().isEmpty() && TABLE.containsKey(island + "|" + target.area())) {
            return Optional.of(target.area());
        }
        if (name.contains("glacite walker")) return Optional.of("Great Ice Wall");
        if (name.contains("goblin slayer")) return Optional.of("Goblin Burrows");
        return gem(name).map(g -> "Glacite " + g);
    }

    // Each vein group has one name and potentially many rows in the table.
    static List<String> placesFor(Target target, String island) {
        return placeFor(target, island).stream().toList();
    }

    private static final Map<String, List<Spot>> TABLE = new TreeMap<>();
    private static final int INVALID = load();
    private final String island;
    private final Map<String, Mean> learned = new TreeMap<>();
    private final Map<String, Spot> players = new HashMap<>();

    CommissionPlaces(String island, String saved) {
        this.island = island;
        for (String entry : saved.split(";")) {
            String[] f = entry.split("\\|", -1);
            if (f.length != 6 || !TABLE.containsKey(f[0] + "|" + f[1])) continue;
            try {
                int count = Integer.parseInt(f[5]);
                if (count > 0 && count <= 200) {
                    learned.put(f[0] + "|" + f[1], new Mean(point(f), count));
                }
            } catch (IllegalArgumentException ignored) {
                // Keep other places, including those on the other island.
            }
        }
    }

    private static Vec3 point(String[] f) {
        Vec3 p = new Vec3(Double.parseDouble(f[2]), Double.parseDouble(f[3]), Double.parseDouble(f[4]));
        if (!Double.isFinite(p.x() + p.y() + p.z())
                || (f[0].equals(MiningTab.CRYSTAL_HOLLOWS) && !StructureLocations.inside(p))) {
            throw new IllegalArgumentException("Invalid position");
        }
        return p;
    }

    static int invalidRows() {
        return INVALID;
    }

    private static int load() {
        int errors = 0;
        try (var input = CommissionPlaces.class.getResourceAsStream("/data/mining/commission_places.csv")) {
            if (input == null) return 1;
            var reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
            for (String row; (row = reader.readLine()) != null;) {
                if (row.isBlank() || row.startsWith("#") || row.equals("island,place,x,y,z,source,note")) continue;
                String[] f = row.split(",", -1);
                if (f.length != 7 || f[1].isBlank()
                        || !(f[0].equals(MiningTab.DWARVEN_MINES) || f[0].equals(MiningTab.CRYSTAL_HOLLOWS))) {
                    errors++;
                    continue;
                }
                try {
                    Source source = Source.valueOf(f[5]);
                    boolean empty = f[2].isEmpty() && f[3].isEmpty() && f[4].isEmpty();
                    // Another project's row is a block. Its middle is where a player stands, as in a place we learned.
                    double middle = source == Source.OPEN_DATA ? .5 : 0;
                    Spot spot = empty ? null : new Spot(point(f).add(middle, 0, middle), source);
                    List<Spot> spots = TABLE.computeIfAbsent(f[0] + "|" + f[1], ignored -> new ArrayList<>());
                    if (spot != null) spots.add(spot);
                } catch (IllegalArgumentException ignored) {
                    errors++;
                }
            }
        } catch (IOException ignored) {
            errors++;
        }
        return errors;
    }

    /** The places that come with the mod, whatever the player taught or set. */
    static List<Spot> bundled(String island, String place) {
        return List.copyOf(TABLE.getOrDefault(island + "|" + place, List.of()));
    }

    List<String> names() {
        String prefix = island + "|";
        return TABLE.keySet().stream().filter(k -> k.startsWith(prefix)).map(k -> k.substring(prefix.length())).toList();
    }

    List<Spot> spots(String place) {
        if (players.containsKey(place)) return List.of(players.get(place));
        String key = island + "|" + place;
        Mean mean = learned.get(key);
        if (mean != null) return List.of(new Spot(mean.pos(), Source.LEARNED));
        return bundled(island, place);
    }

    /** The player's own place and those that come with the mod. */
    List<Spot> withBundled(String place) {
        List<Spot> all = new ArrayList<>(spots(place));
        if (!all.isEmpty() && all.getFirst().source().own()) all.addAll(bundled(island, place));
        return all;
    }

    void override(String place, Vec3 pos) {
        if (pos == null) players.remove(place);
        else players.put(place, new Spot(pos, Source.PLAYER));
    }

    boolean learn(String place, Vec3 feet, long millisecondsInside) {
        String key = island + "|" + place;
        if (millisecondsInside < 3000 || !TABLE.containsKey(key) || !Double.isFinite(feet.x() + feet.y() + feet.z())
                || (island.equals(MiningTab.CRYSTAL_HOLLOWS) && !StructureLocations.inside(feet))) return false;
        Mean old = learned.getOrDefault(key, new Mean(feet, 0));
        if (old.samples() >= 200) return false;
        Vec3 p = old.pos();
        int n = old.samples() + 1;
        learned.put(key, new Mean(p.add((feet.x() - p.x()) / n, (feet.y() - p.y()) / n,
                (feet.z() - p.z()) / n), n));
        return true;
    }

    String save() {
        return learned.entrySet().stream().map(e -> {
            Vec3 p = e.getValue().pos();
            return e.getKey() + "|" + p.x() + "|" + p.y() + "|" + p.z() + "|" + e.getValue().samples();
        }).collect(Collectors.joining(";"));
    }
}
