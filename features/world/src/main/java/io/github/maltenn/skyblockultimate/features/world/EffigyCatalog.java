package io.github.maltenn.skyblockultimate.features.world;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

final class EffigyCatalog {
    record Effigy(int index, int x, int y, int z) {}

    private EffigyCatalog() {}

    private static final List<Effigy> BUNDLED = read();

    static List<Effigy> load() { return BUNDLED; }

    private static List<Effigy> read() {
        try (var input = EffigyCatalog.class.getResourceAsStream("/data/world/blood_effigies.csv")) {
            return input == null ? List.of() : parse(new String(input.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            return List.of();
        }
    }

    static List<Effigy> parse(String text) {
        List<Effigy> rows = new ArrayList<>();
        try {
            for (String line : text.lines().map(String::strip).toList()) {
                if (line.isEmpty() || line.startsWith("#") || line.equals("index,x,y,z,source,note")) continue;
                String[] fields = line.split(",", 6);
                if (fields.length != 6 || fields[4].isBlank()) return List.of();
                int index = Integer.parseInt(fields[0]);
                if (index < 1 || index > 6 || rows.stream().anyMatch(e -> e.index == index)) return List.of();
                rows.add(new Effigy(index, Integer.parseInt(fields[1]), Integer.parseInt(fields[2]),
                        Integer.parseInt(fields[3])));
            }
        } catch (NumberFormatException ignored) {
            return List.of();
        }
        return List.copyOf(rows);
    }
}
