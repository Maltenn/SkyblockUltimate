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
