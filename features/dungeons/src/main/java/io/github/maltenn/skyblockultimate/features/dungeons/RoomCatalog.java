package io.github.maltenn.skyblockultimate.features.dungeons;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class RoomCatalog {
    record Room(String name, String type, String shape, int secrets, int crypts) {
        int size() {
            return switch (shape) {
                case "1x1" -> 1;
                case "1x2" -> 2;
                case "1x3", "L" -> 3;
                case "1x4", "2x2" -> 4;
                default -> throw new IllegalArgumentException(shape);
            };
        }
    }

    static final Map<Integer, Room> CORES = load();
    private static final Map<String, Room> NAMES = new HashMap<>();
    /** Secrets of a usual room, by its squares. */
    private static final double[] USUAL = new double[5];

    static {
        var rooms = new int[5];
        for (var room : new HashSet<>(CORES.values())) {
            NAMES.putIfAbsent(room.name, room);
            if (!room.type.equals("normal")) continue;
            rooms[room.size()]++;
            USUAL[room.size()] += room.secrets;
        }
        for (int i = 1; i < 5; i++) USUAL[i] /= Math.max(1, rooms[i]);
    }

    /** Null for a name that is not in the list. */
    static Room named(String name) { return NAMES.get(name); }

    static double usualSecrets(int squares) { return USUAL[Math.clamp(squares, 1, 4)]; }

    private static Map<Integer, Room> load() {
        var result = new HashMap<Integer, Room>();
        var stream = RoomCatalog.class.getResourceAsStream("/data/dungeons/rooms.csv");
        try (var reader = new BufferedReader(new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null;) {
                if (line.startsWith("#") || line.startsWith("name,")) continue;
                var f = line.split(",");
                var room = new Room(f[0], f[1], f[2], Integer.parseInt(f[3]), Integer.parseInt(f[4]));
                for (var key : f[5].split(";")) {
                    if (result.put(Integer.valueOf(key), room) != null)
                        throw new IllegalArgumentException("Duplicate room core " + key);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Map.copyOf(result);
    }
}
