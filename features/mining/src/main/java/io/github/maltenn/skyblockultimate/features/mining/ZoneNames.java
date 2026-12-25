package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;

/** The names of the four zones, each in its corner of the Nucleus. */
final class ZoneNames {
    /** Closer than this the player stands at the zone and its name is in the way. */
    private static final double NEAR = 8;

    private ZoneNames() {}

    /** @param height steps of eight blocks, so walking up a slope does not draw everything again */
    record Key(long version, long height, HollowsZone hidden) {}

    static Key key(Vec3 feet, long version) {
        boolean west = feet.x() < ZoneMap.CENTER, north = feet.z() < ZoneMap.CENTER;
        double corner = ZoneMap.NUCLEUS_SIDE - ZoneMap.NUCLEUS_ERROR;
        double dx = Math.abs(feet.x() - ZoneMap.CENTER) - corner, dz = Math.abs(feet.z() - ZoneMap.CENTER) - corner;
        return new Key(version, Math.round(feet.y() / 8),
                Math.hypot(dx, dz) < NEAR ? ZoneMap.quadrant(west, north) : null);
    }

    static List<Shape> draw(Key key, ZoneMap map) {
        List<Shape> shapes = new ArrayList<>();
        for (var name : map.corners(key.height * 8 + 4)) {
            if (name.zone() != key.hidden) {
                shapes.add(new Shape.Label(name.at(), name.zone().label, name.zone().argb, true, false));
            }
        }
        return shapes;
    }
}
