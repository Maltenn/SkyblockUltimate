package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Map facts from Odin Supply.kt, NoPre.kt and BuildHelper.kt (BSD-3-Clause, kuudra_crates.LICENSE.txt). */
enum CrateSpot {
    TRIANGLE("Triangle", -67, 77, -122, new Vec3(-94, 78, -106), 15),
    X("X", -142, 77, -151, new Vec3(-106, 78, -112), 30),
    EQUALS("Equals", -65, 76, -87, new Vec3(-98, 78, -99), 15),
    SLASH("Slash", -113, 77, -68, new Vec3(-106, 78, -99), 15),
    SHOP("Shop", -81, 76, -143, new Vec3(-98, 78, -112), 0),
    X_CANNON("X Cannon", -143, 76, -125, new Vec3(-110, 78, -106), 0),
    SQUARE("Square", -143, 76, -80, null, 0);

    private static final int STANDARD_RADIUS = 18, CANNON_RADIUS = 16, SQUARE_RADIUS = 20;
    /** The middle of the six places, where Odin writes the build progress. */
    static final Vec3 BALLISTA = new Vec3(-101.5, 78, -105.5);
    /** The places are at least seven blocks apart, and a tag may float well above its block. */
    private static final double SAME = 3, TAG_HEIGHT = 8;
    private static final List<Vec3> DROPS = Arrays.stream(values()).flatMap(spot -> spot.drop.stream()).toList();
    final String id = name().toLowerCase(Locale.ROOT);
    final String label;
    final Vec3 pickup;
    final Optional<Vec3> drop;
    final int preRadius;

    CrateSpot(String label, int x, int y, int z, Vec3 drop, int preRadius) {
        this.label = label;
        pickup = new Vec3(x, y, z);
        this.drop = Optional.ofNullable(drop);
        this.preRadius = preRadius;
    }

    boolean pre() { return preRadius > 0; }

    /** The spot whose crate goes to this place, or null. */
    static CrateSpot atDrop(Vec3 place) {
        for (var spot : values()) {
            if (spot.drop.isPresent() && distance(spot.drop.get(), place) <= SAME) return spot;
        }
        return null;
    }

    int matchRadius() {
        return switch (this) {
            case X_CANNON -> CANNON_RADIUS;
            case SQUARE -> SQUARE_RADIUS;
            default -> STANDARD_RADIUS;
        };
    }

    /** The six places a crate is brought to, one for each spot but Square. */
    static List<Vec3> drops() { return DROPS; }

    /** The known place under a tag, or where the tag is when no known place is there. */
    static Vec3 drop(Vec3 tag) {
        var spot = atDrop(tag);
        return spot == null ? tag : spot.drop.filter(p -> Math.abs(p.y() - tag.y()) <= TAG_HEIGHT).orElse(tag);
    }

    static CrateSpot parse(String name) {
        String key = name.replace(" ", "").replace("_", "");
        for (var spot : values()) if (spot.id.replace("_", "").equalsIgnoreCase(key)) return spot;
        return null;
    }

    static double distance(Vec3 a, Vec3 b) {
        return Math.hypot(a.x() - b.x(), a.z() - b.z());
    }

    static CrateSpot nearest(Vec3 point, boolean preOnly) {
        CrateSpot best = null;
        double closest = Double.POSITIVE_INFINITY;
        for (var spot : values()) {
            if (preOnly && !spot.pre()) continue;
            double distance = distance(point, spot.pickup);
            if (distance < closest && distance <= (preOnly ? spot.preRadius : spot.matchRadius())) {
                closest = distance;
                best = spot;
            }
        }
        return best;
    }
}
