package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Set;

final class PrecisionSpot {
    static final String CRIT = "minecraft:crit";
    static final String HAPPY = "minecraft:happy_villager";
    static final Set<String> TYPES = Set.of(CRIT, HAPPY);
    private static final double MARGIN = .15;
    private static final long AIM_GRACE = 150;

    enum State { OFF, AIMED }

    private Vec3 corner, position;
    private String face;
    private long last, happy;
    private long hold = 400;
    private State state = State.OFF;

    void target(Vec3 next) {
        if (next == null || !next.equals(corner)) clear();
        corner = next;
    }

    void clear() {
        position = null;
        face = null;
        state = State.OFF;
    }

    void hold(long millis) { hold = millis; }
    long deadline() { return last + hold; }
    boolean live(long now) { return position != null && now < deadline(); }
    Vec3 position() { return position; }
    String face() { return face; }
    State state() { return state; }

    static boolean near(Vec3 point, Vec3 block) {
        return !outside(point.x() - block.x()) && !outside(point.y() - block.y())
                && !outside(point.z() - block.z());
    }

    boolean offer(String type, Vec3 point, Vec3 block, long at) {
        target(block);
        if (block == null || !near(point, block) || !TYPES.contains(type) || (position != null && at < last)) return false;
        double x = point.x() - block.x();
        double y = point.y() - block.y();
        double z = point.z() - block.z();

        boolean same = live(at) && point.equals(position);
        if (HAPPY.equals(type)) {
            state = State.AIMED;
            happy = at;
        } else if (!same || at - happy > AIM_GRACE) {
            state = State.OFF;
        }
        if (!same) face = nearest(x, y, z);
        position = point;
        last = at;
        return true;
    }

    private static boolean outside(double offset) {
        return offset < -MARGIN || offset > 1 + MARGIN;
    }

    private static String nearest(double x, double y, double z) {
        double dx = Math.min(Math.abs(x), Math.abs(1 - x));
        double dy = Math.min(Math.abs(y), Math.abs(1 - y));
        double dz = Math.min(Math.abs(z), Math.abs(1 - z));
        if (dy <= dx && dy <= dz) return y < .5 ? "down" : "up";
        if (dx <= dz) return x < .5 ? "west" : "east";
        return z < .5 ? "north" : "south";
    }

    Box surface() {
        return switch (face) {
            case "up" -> new Box(corner.add(0, 1.01, 0), corner.add(1, 1.01, 1));
            case "down" -> new Box(corner.add(0, -.01, 0), corner.add(1, -.01, 1));
            case "east" -> new Box(corner.add(1.01, 0, 0), corner.add(1.01, 1, 1));
            case "west" -> new Box(corner.add(-.01, 0, 0), corner.add(-.01, 1, 1));
            case "south" -> new Box(corner.add(0, 0, 1.01), corner.add(1, 1, 1.01));
            case "north" -> new Box(corner.add(0, 0, -.01), corner.add(1, 1, -.01));
            default -> throw new IllegalStateException(face);
        };
    }
}
