package io.github.maltenn.skyblockultimate.features.world.lobby;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** The bundled places of one winter, by lobby. Hypixel hides every present anew each year. */
record LobbyPlaces(int year, Map<String, List<Place>> lobbies) {
    static final LobbyPlaces NONE = new LobbyPlaces(0, Map.of());
    static final LobbyPlaces BUNDLED = load();
    /** From the feet to the block. The two closest places are fifteen blocks apart. */
    static final int MATCH_BLOCKS = 7;

    private static final Map<String, String> NAMES = Map.ofEntries(Map.entry("lobby", "Main lobby"),
            Map.entry("tntlobby", "TNT Games"), Map.entry("blitzlobby", "Blitz SG"),
            Map.entry("megawallslobby", "Mega Walls"), Map.entry("arcadelobby", "Arcade"),
            Map.entry("mcgolobby", "Cops and Crims"), Map.entry("uhclobby", "UHC"), Map.entry("bglobby", "Warlords"),
            Map.entry("smashlobby", "Smash Heroes"), Map.entry("housinglobby", "Housing"),
            Map.entry("swlobby", "SkyWars"), Map.entry("legacylobby", "Classic Games"),
            Map.entry("prototypelobby", "Prototype"), Map.entry("bedwarslobby", "Bed Wars"),
            Map.entry("mmlobby", "Murder Mystery"), Map.entry("bblobby", "Build Battle"),
            Map.entry("duelslobby", "Duels"), Map.entry("woollobby", "Wool Games"));

    /** @param ways how to get in where that is not plain, the outermost first */
    record Place(int index, int x, int y, int z, List<Vec3> ways) {
        Vec3 center() { return new Vec3(x + .5, y + .5, z + .5); }
        double distance(Vec3 feet) { return center().distanceTo(feet); }
    }

    List<Place> in(String lobby) { return lobbies.getOrDefault(lobby, List.of()); }

    Optional<Place> near(String lobby, Vec3 feet) {
        return in(lobby).stream().filter(p -> p.distance(feet) <= MATCH_BLOCKS)
                .min(Comparator.comparingDouble(p -> p.distance(feet)));
    }

    /** What the player calls a lobby. */
    static String name(String lobby) {
        String known = NAMES.get(lobby);
        if (known != null) return known;
        String plain = lobby.endsWith("lobby") ? lobby.substring(0, lobby.length() - 5) : lobby;
        return plain.isEmpty() ? lobby : plain.substring(0, 1).toUpperCase(Locale.ROOT) + plain.substring(1);
    }

    private static LobbyPlaces load() {
        try (var stream = LobbyPlaces.class.getResourceAsStream("/data/world/lobby_presents.csv")) {
            return stream == null ? NONE : parse(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException unreadable) {
            return NONE;
        }
    }

    /** One wrong row empties the list, since finds are saved by number. */
    static LobbyPlaces parse(String text) {
        var lobbies = new LinkedHashMap<String, List<Place>>();
        int year = 0;
        try {
            for (String line : text.lines().map(String::strip).toList()) {
                if (line.isEmpty() || line.startsWith("#") || line.equals("year,lobby,index,x,y,z,ways,source,note")) continue;
                String[] row = line.split(",", -1);
                if (row.length != 9 || row[1].isBlank() || row[7].isBlank()) return NONE;
                int of = Integer.parseInt(row[0]);
                if (year != 0 && of != year) return NONE;
                year = of;
                var places = lobbies.computeIfAbsent(row[1], ignored -> new ArrayList<>());
                if (Integer.parseInt(row[2]) != places.size() + 1) return NONE;
                var ways = new ArrayList<Vec3>();
                if (!row[6].isEmpty()) for (String way : row[6].split(";")) {
                    String[] at = way.split(" ");
                    ways.add(new Vec3(Integer.parseInt(at[0]) + .5, Integer.parseInt(at[1]), Integer.parseInt(at[2]) + .5));
                }
                places.add(new Place(places.size() + 1, Integer.parseInt(row[3]), Integer.parseInt(row[4]),
                        Integer.parseInt(row[5]), List.copyOf(ways)));
            }
        } catch (NumberFormatException | ArrayIndexOutOfBoundsException malformed) {
            return NONE;
        }
        lobbies.replaceAll((lobby, places) -> List.copyOf(places));
        return lobbies.isEmpty() ? NONE : new LobbyPlaces(year, lobbies);
    }
}
