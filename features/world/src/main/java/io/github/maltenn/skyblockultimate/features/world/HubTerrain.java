package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.SpadeCurve.Fit;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.zip.GZIPInputStream;

/**
 * The Hub as it always is: its highest blocks, and the grass a burrow could be on. It knows nothing about where one is
 * now. Both files come unchanged from SBO (Apache-2.0, notice beside them). The seconds were measured by the same project.
 */
final class HubTerrain {
    static final HubTerrain NONE = new HubTerrain(new long[0], 0, 0, 0, 0, new byte[0], new BitSet());
    /** Ground this far above the straight way is flown around or over. */
    private static final double HIGH = 8.5;
    private static final double HIGH_SECONDS = .0075;
    /** Tree tops all along the way hide the burrow and stop teleports. */
    private static final double TREE_SECONDS = .38;
    private static final double STEP = 2;

    private static final class Hub {
        static final HubTerrain MAP = read();
    }

    private final long[] spots;
    private final int minX, minZ, sizeX, sizeZ;
    private final byte[] top;
    private final BitSet trees;

    HubTerrain(long[] spots, int minX, int minZ, int sizeX, int sizeZ, byte[] top, BitSet trees) {
        this.spots = spots;
        this.minX = minX;
        this.minZ = minZ;
        this.sizeX = sizeX;
        this.sizeZ = sizeZ;
        this.top = top;
        this.trees = trees;
    }

    /** Read at the first use, a few milliseconds. */
    static HubTerrain hub() { return Hub.MAP; }

    private static DataInputStream open(String name) throws IOException {
        var stream = HubTerrain.class.getResourceAsStream("/data/world/" + name);
        if (stream == null) throw new IOException("missing " + name);
        return new DataInputStream(new BufferedInputStream(new GZIPInputStream(stream, 1 << 15), 1 << 15));
    }

    private static HubTerrain read() {
        try (var list = open("hub_spots.bin.gz"); var surface = open("hub_surface.bin.gz")) {
            long[] spots = new long[list.readInt()];
            for (int i = 0; i < spots.length; i++) {
                int x = list.readShort(), y = list.readUnsignedByte(), z = list.readShort();
                spots[i] = key(x, y, z);
            }
            Arrays.sort(spots);
            int minX = surface.readInt(), minZ = surface.readInt(), sizeX = surface.readInt(), sizeZ = surface.readInt();
            byte[] top = surface.readNBytes(sizeX * sizeZ);
            var trees = BitSet.valueOf(surface.readNBytes((top.length + 7) / 8));
            return top.length == sizeX * sizeZ ? new HubTerrain(spots, minX, minZ, sizeX, sizeZ, top, trees) : NONE;
        } catch (IOException | RuntimeException unreadable) {
            return NONE;
        }
    }

    private static long key(int x, int y, int z) {
        return ((long) (x + 0x8000) & 0xFFFF) << 24 | ((long) (z + 0x8000) & 0xFFFF) << 8 | y & 0xFF;
    }

    /** Whether this was open grass when the map was made. */
    boolean spot(Fit block) { return Arrays.binarySearch(spots, key(block.x(), block.y(), block.z())) >= 0; }

    /** Those on mapped grass, or none when the map knows none of them. */
    List<Fit> spots(List<Fit> blocks) { return blocks.stream().filter(this::spot).toList(); }

    /**
     * Where somebody at this height stands: a place above the highest block there was a jump or a flight. One below it may
     * be under a roof or a tree, and stays.
     */
    int stand(int x, int y, int z) {
        int cx = x - minX, cz = z - minZ;
        if (cx < 0 || cz < 0 || cx >= sizeX || cz >= sizeZ) return y;
        int height = top[cz * sizeX + cx] & 0xFF;
        return height == 0 ? y : Math.min(y, height + 1);
    }

    /** Seconds a flight takes on top of its length: high ground in between, and tree tops. */
    double detour(Vec3 from, Vec3 to) {
        double dx = to.x() - from.x(), dy = to.y() - from.y(), dz = to.z() - from.z();
        int steps = Math.max(2, (int) (Math.hypot(dx, dz) / STEP)), known = 0, high = 0, leafy = 0;
        for (int i = 1; i < steps; i++) {
            double part = (double) i / steps;
            int x = (int) Math.floor(from.x() + dx * part) - minX, z = (int) Math.floor(from.z() + dz * part) - minZ;
            if (x < 0 || z < 0 || x >= sizeX || z >= sizeZ) continue;
            int cell = z * sizeX + x, height = top[cell] & 0xFF;
            if (height == 0) continue;
            known++;
            if (trees.get(cell)) leafy++;
            if (height > from.y() + dy * part + HIGH) high++;
        }
        return known == 0 ? 0 : HIGH_SECONDS * STEP * high + TREE_SECONDS * leafy / known;
    }
}
