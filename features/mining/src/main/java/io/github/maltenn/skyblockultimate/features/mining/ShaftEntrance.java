package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;

final class ShaftEntrance {
    static final String BLOCK = "minecraft:ladder";
    // SkyHanni MineshaftWaypointManager geometry, pending a recording for each facing.
    private static final int FORWARD = 7, RIGHT = 2, DOWN = 15;

    enum Facing { SOUTH, WEST, NORTH, EAST }
    record Exit(Vec3 position, Facing facing) {}
    record Ladder(Vec3 position, boolean confirmed) {}

    static Exit exit(Vec3 feet, double yaw) {
        return new Exit(feet, Facing.values()[Math.floorMod(Math.round(yaw / 90), 4)]);
    }

    static Ladder ladderGuess(Exit exit) {
        Vec3 p = exit.position();
        return new Ladder(switch (exit.facing()) {
            case SOUTH -> p.add(-RIGHT, -DOWN, FORWARD);
            case WEST -> p.add(-FORWARD, -DOWN, -RIGHT);
            case NORTH -> p.add(RIGHT, -DOWN, -FORWARD);
            case EAST -> p.add(FORWARD, -DOWN, RIGHT);
        }, false);
    }

    static Ladder refine(Ladder current, List<BlockSeen> blocks) {
        Vec3 p = current.position();
        Ladder best = current;
        for (var block : blocks) {
            if (block.holder() != BlockSeen.Holder.PLACED || !BLOCK.equals(block.block())) continue;
            Vec3 b = block.position();
            double x = b.x() - Math.floor(p.x()), z = b.z() - Math.floor(p.z());
            if (x * x + z * z > (current.confirmed() ? 0 : 9)) continue;
            if (!best.confirmed() || b.y() < best.position().y()) best = new Ladder(b, true);
        }
        return best;
    }

    private ShaftEntrance() {}
}
