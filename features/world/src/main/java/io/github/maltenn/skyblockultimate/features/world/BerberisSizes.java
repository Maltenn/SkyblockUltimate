package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

/** How many bushes a field has, for the first visit. The file has no order, and a field the player learned counts for itself. */
final class BerberisSizes {
    /** Two middles are never closer than this to each other's half way. */
    static final double APART = 10;
    /** How far from the middle the player is still at the field. */
    private static final double REACH = 16, HEIGHT = 6;

    record Field(Vec3 middle, long bushes) {}

    static final List<Field> ALL = load();

    private BerberisSizes() {}

    /** The nearest field the player stands at, or null. */
    static Field at(Vec3 feet) {
        Field best = null;
        double nearest = REACH * REACH;
        for (int i = 0; i < ALL.size(); i++) {
            var field = ALL.get(i);
            double x = field.middle.x() - feet.x(), z = field.middle.z() - feet.z(), d = x * x + z * z;
            if (d > nearest || Math.abs(field.middle.y() - feet.y()) > HEIGHT) continue;
            nearest = d;
            best = field;
        }
        return best;
    }

    private static List<Field> load() {
        try (var in = Objects.requireNonNull(BerberisSizes.class.getResourceAsStream("/data/world/berberis_fields.csv"))) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().filter(line -> !line.startsWith("#")).skip(1)
                    .map(line -> line.split(",", -1)).map(f -> new Field(new Vec3(Integer.parseInt(f[1]) + .5,
                            Integer.parseInt(f[2]), Integer.parseInt(f[3]) + .5), Long.parseLong(f[4]))).toList();
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read berberis_fields.csv", e);
        }
    }
}
