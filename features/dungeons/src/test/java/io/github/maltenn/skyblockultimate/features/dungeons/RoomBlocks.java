package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.GroundBlocks;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.world.GroundReader;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * A room made of blocks for tests, in room blocks: a closed box with a floor to walk on at height 70. The rest is up to
 * the test. Blocks count as in {@link GroundBlocks}.
 */
final class RoomBlocks implements GroundReader.Source {
    static final int WALL = 16;
    GroundReader reader = new GroundReader();
    private final Map<Long, byte[]> sections = new HashMap<>();
    private final Set<Integer> cells;
    private final int top;
    boolean loaded = true;

    RoomBlocks(Set<Integer> cells, int top) {
        this.cells = cells;
        this.top = top;
        reader.setSource(this);
        empty();
    }

    /** The bare room again. Columns beyond its corners are never asked for. */
    RoomBlocks empty() {
        var corners = RoomFrame.corners(cells, top);
        for (int x = (int) corners.getFirst().x(); x <= corners.get(2).x(); x++) {
            for (int z = (int) corners.getFirst().z(); z <= corners.get(2).z(); z++) {
                boolean room = RoomWalk.belongs(x, z, cells);
                boolean edge = !room || !RoomWalk.belongs(x - 1, z, cells) || !RoomWalk.belongs(x + 1, z, cells)
                        || !RoomWalk.belongs(x, z - 1, cells) || !RoomWalk.belongs(x, z + 1, cells);
                for (int y = 40; y <= top; y++) put(x, y, z, edge || y == 69 || y == top ? WALL : 0);
            }
        }
        return this;
    }

    /** In world blocks. */
    void put(int x, int y, int z, int height) {
        sections.computeIfAbsent(key(x >> 4, y >> 4, z >> 4), _ -> new byte[4096])[(x & 15) + 16 * ((z & 15) + 16 * (y & 15))] = (byte) height;
        reader.changed(x, y, z, height);
    }

    /** From the room's north-west corner, inclusive. */
    RoomBlocks fill(int x1, int y1, int z1, int x2, int y2, int z2, int height) {
        for (int x = x1; x <= x2; x++) for (int y = y1; y <= y2; y++) for (int z = z1; z <= z2; z++) put(x - 200, y, z - 200, height);
        return this;
    }

    private static long key(int x, int y, int z) { return (long) (x + 512) << 40 | (long) (y + 512) << 20 | z + 512; }

    @Override public boolean available() { return true; }

    @Override public GroundReader.Section read(int x, int y, int z, byte[] into) {
        if (!loaded) return GroundReader.Section.UNLOADED;
        var section = sections.get(key(x, y, z));
        if (section == null) return GroundReader.Section.EMPTY;
        System.arraycopy(section, 0, into, 0, 4096);
        return GroundReader.Section.READ;
    }

    static Vec3 at(double x, double y, double z) { return new Vec3(-200 + x, y, -200 + z); }

    RoomWalk walk(int top) {
        var corners = RoomFrame.corners(cells, top);
        Vec3 min = new Vec3(corners.getFirst().x(), 50, corners.getFirst().z()), max = new Vec3(corners.get(2).x(), top - 1, corners.get(2).z());
        var ground = reader.read(min, max);
        for (int i = 0; i < 400 && !ground.ready(); i++) reader.tick();
        var walk = new RoomWalk(ground, min, max, cells);
        while (!walk.built()) walk.build(1000);
        return walk;
    }

    /** Whether a body on the way from a to b stays out of the blocks. */
    boolean clear(Vec3 a, Vec3 b) {
        double length = a.distanceTo(b);
        for (double at = 0; at <= length; at += .1) {
            double t = length == 0 ? 0 : at / length, y = a.y() + (b.y() - a.y()) * t + 1.3;
            int x = (int) Math.floor(a.x() + (b.x() - a.x()) * t), z = (int) Math.floor(a.z() + (b.z() - a.z()) * t);
            var section = sections.get(key(x >> 4, (int) Math.floor(y) >> 4, z >> 4));
            int block = section == null ? 0 : section[(x & 15) + 16 * ((z & 15) + 16 * ((int) Math.floor(y) & 15))];
            if (block > (y - Math.floor(y)) * 16 && Arrays.binarySearch(new int[] {-2, -1, 0}, block) < 0) return false;
        }
        return true;
    }
}
