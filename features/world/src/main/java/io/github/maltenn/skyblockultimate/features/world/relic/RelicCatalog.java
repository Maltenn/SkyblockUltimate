package io.github.maltenn.skyblockultimate.features.world.relic;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** The bundled places. One wrong row empties the list, since its number is what a profile saves. */
final class RelicCatalog {
    static final int COUNT = 28;
    static final List<Relic> BUNDLED = load();

    /** Where the eyes are beside a relic: the relic itself is one to four blocks away, mostly at this height. */
    record Relic(int index, int x, int y, int z) {
        Vec3 center() { return new Vec3(x + .5, y + .5, z + .5); }
        double distance(Vec3 feet) { return center().distanceTo(feet); }
    }

    private RelicCatalog() {}

    private static List<Relic> load() {
        try (var stream = RelicCatalog.class.getResourceAsStream("/data/world/spider_relics.csv")) {
            return stream == null ? List.of() : parse(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException unreadable) {
            return List.of();
        }
    }

    static List<Relic> parse(String text) {
        List<Relic> relics = new ArrayList<>();
        try {
            for (String line : text.lines().map(String::strip).toList()) {
                if (line.isEmpty() || line.startsWith("#") || line.equals("index,x,y,z,source,note")) continue;
                String[] row = line.split(",", -1);
                if (row.length != 6 || row[4].isBlank() || Integer.parseInt(row[0]) != relics.size() + 1) return List.of();
                relics.add(new Relic(relics.size() + 1, Integer.parseInt(row[1]), Integer.parseInt(row[2]),
                        Integer.parseInt(row[3])));
            }
        } catch (NumberFormatException malformed) {
            return List.of();
        }
        boolean distinct = relics.stream().map(Relic::center).distinct().count() == COUNT;
        return relics.size() == COUNT && distinct ? List.copyOf(relics) : List.of();
    }
}
