package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Optional;

final class NodeFace {
    private static final double LOW = .25;
    private static final double HIGH = .75;
    private static final double EPSILON = 1e-6;

    enum Face { UP, DOWN, EAST, WEST, SOUTH, NORTH }
    record Hit(int x, int y, int z, Face face) {
        Vec3 corner() { return new Vec3(x, y, z); }
    }

    private NodeFace() {}

    static Optional<Hit> of(Vec3 p) {
        int x = (int) Math.floor(p.x());
        int y = (int) Math.floor(p.y());
        int z = (int) Math.floor(p.z());
        int dy = offset(p.y() - y);
        if (dy != 0) return Optional.of(new Hit(x, y + dy, z, dy < 0 ? Face.UP : Face.DOWN));
        int dx = offset(p.x() - x);
        if (dx != 0) return Optional.of(new Hit(x + dx, y, z, dx < 0 ? Face.EAST : Face.WEST));
        int dz = offset(p.z() - z);
        if (dz != 0) return Optional.of(new Hit(x, y, z + dz, dz < 0 ? Face.SOUTH : Face.NORTH));
        return Optional.empty();
    }

    private static int offset(double fraction) {
        if (Math.abs(fraction - LOW) <= EPSILON) return -1;
        return Math.abs(fraction - HIGH) <= EPSILON ? 1 : 0;
    }
}
