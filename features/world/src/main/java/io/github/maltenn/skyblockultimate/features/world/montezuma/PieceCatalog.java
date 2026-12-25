package io.github.maltenn.skyblockultimate.features.world.montezuma;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** The bundled places. One wrong row empties the list, since its number is what a profile saves. */
final class PieceCatalog {
    static final int COUNT = 9;
    static final List<Piece> BUNDLED = load();

    /** @param hint how to get at it from there */
    record Piece(int index, String zone, int x, int y, int z, String hint) {
        Vec3 center() { return new Vec3(x + .5, y + .5, z + .5); }
        double distance(Vec3 feet) { return center().distanceTo(feet); }
    }

    private PieceCatalog() {}

    private static List<Piece> load() {
        try (var stream = PieceCatalog.class.getResourceAsStream("/data/world/montezuma.csv")) {
            return stream == null ? List.of() : parse(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException unreadable) {
            return List.of();
        }
    }

    static List<Piece> parse(String text) {
        List<Piece> pieces = new ArrayList<>();
        try {
            for (String line : text.lines().map(String::strip).toList()) {
                if (line.isEmpty() || line.startsWith("#") || line.equals("index,zone,x,y,z,hint,source,note")) continue;
                String[] row = line.split(",", -1);
                if (row.length != 8 || row[1].isBlank() || row[5].isBlank() || row[6].isBlank()
                        || Integer.parseInt(row[0]) != pieces.size() + 1) return List.of();
                pieces.add(new Piece(pieces.size() + 1, row[1], Integer.parseInt(row[2]), Integer.parseInt(row[3]),
                        Integer.parseInt(row[4]), row[5]));
            }
        } catch (NumberFormatException malformed) {
            return List.of();
        }
        boolean distinct = pieces.stream().map(Piece::center).distinct().count() == COUNT;
        return pieces.size() == COUNT && distinct ? List.copyOf(pieces) : List.of();
    }
}
