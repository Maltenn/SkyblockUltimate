package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayDeque;
import java.util.OptionalInt;

/**
 * Says once per approach how many blocks are left before the bedrock around the Crystal Hollows. Only the known,
 * fixed size of the island and the player's own way are used, never a block. Someone who walks or looks around is
 * not digging a tunnel, so nothing is said without a block mined and a straight way behind the player.
 */
final class HollowsEdge {
    private enum Wall { WEST, EAST, NORTH, SOUTH }
    private record Step(long at, Vec3 feet) {}

    private static final int FIRST = (int) ZoneMap.LOW, LAST = (int) ZoneMap.HIGH - 1;
    private static final long WAY_MS = 4000, MINED_MS = 2000;
    /** How far the player came in that time, and how far aside at most. */
    private static final double ALONG = 3, ASIDE = 1.5;
    /** Going back this much further than the warning begins a new approach. */
    private static final int AGAIN = 6;

    private final ArrayDeque<Step> way = new ArrayDeque<>();
    private long mined = Long.MIN_VALUE / 2;
    private Wall told;

    void mined(long now) { mined = now; }

    void clear() {
        way.clear();
        told = null;
    }

    /** @return the blocks left, when that is news */
    OptionalInt walk(Vec3 feet, long now, int limit) {
        while (!way.isEmpty() && (now - way.getFirst().at() > WAY_MS || now < way.getFirst().at())) way.removeFirst();
        way.addLast(new Step(now, feet));
        if (told != null && left(told, feet) > limit + AGAIN) told = null;
        if (limit <= 0 || now - mined > MINED_MS) return OptionalInt.empty();
        Vec3 from = way.getFirst().feet();
        double dx = feet.x() - from.x(), dz = feet.z() - from.z();
        boolean alongX = Math.abs(dx) > Math.abs(dz);
        if (Math.max(Math.abs(dx), Math.abs(dz)) < ALONG || Math.min(Math.abs(dx), Math.abs(dz)) > ASIDE) return OptionalInt.empty();
        Wall wall = alongX ? dx < 0 ? Wall.WEST : Wall.EAST : dz < 0 ? Wall.NORTH : Wall.SOUTH;
        int left = left(wall, feet);
        if (wall == told || left < 0 || left > limit) return OptionalInt.empty();
        told = wall;
        return OptionalInt.of(left);
    }

    private static int left(Wall wall, Vec3 feet) {
        int x = (int) Math.floor(feet.x()), z = (int) Math.floor(feet.z());
        return switch (wall) {
            case WEST -> x - FIRST;
            case EAST -> LAST - x;
            case NORTH -> z - FIRST;
            case SOUTH -> LAST - z;
        };
    }
}
