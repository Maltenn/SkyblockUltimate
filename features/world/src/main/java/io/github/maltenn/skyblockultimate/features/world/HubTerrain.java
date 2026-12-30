package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.SpadeCurve.Fit;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.zip.GZIPInputStream;

/**
 * The Hub as it always is: its highest blocks, and how often players dug a burrow on each block. It knows nothing about
 * where one is now. Both files come unchanged from SBO (Apache-2.0, notice beside them; burrow_frequency from
 * its commit a43496e of 2026-12-27, counted from what its players dug). The seconds were measured by the same project.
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

    /** Side of the squares the blocks are added up in, for questions about ground rather than one block. */
    private static final int CELL = 16;

    /** Blocks close together: their middle and how often burrows are on them, all added up. */
    record Cell(Vec3 middle, int weight) {}

    /** Each block with its frequency in the lowest byte, sorted. */
    private final long[] spots;
    private List<Cell> cells;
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
        try (var list = open("burrow_frequency.bin.gz"); var surface = open("hub_surface.bin.gz")) {
            long[] spots = new long[list.readInt()];
            for (int i = 0; i < spots.length; i++) {
                int x = list.readShort(), y = list.readUnsignedByte(), z = list.readShort();
                spots[i] = key(x, y, z) << 8 | list.readUnsignedByte();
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

    /**
     * How often burrows are on this block next to the others, 11 to 97. 0 where nobody is known to have dug one, and on a
     * few odd blocks of the list.
     */
    int frequency(Fit block) {
        long key = key(block.x(), block.y(), block.z());
        int at = Arrays.binarySearch(spots, key << 8);
        if (at < 0) at = -at - 1;
        return at < spots.length && spots[at] >>> 8 == key ? (int) (spots[at] & 0xFF) : 0;
    }

    boolean spot(Fit block) { return frequency(block) > 0; }

    /** Percent for the first of these blocks, or 0 when it is the only one or none of them is known. */
    int chance(List<Fit> blocks) {
        if (blocks.size() < 2) return 0;
        int all = 0;
        for (Fit block : blocks) all += frequency(block);
        return all == 0 ? 0 : Math.round(100f * frequency(blocks.getFirst()) / all);
    }

    /** All ground with burrows, a few hundred squares. Empty without a map. */
    List<Cell> cells() {
        if (cells == null) {
            var sums = new HashMap<Long, long[]>();
            for (long spot : spots) {
                long weight = spot & 0xFF, key = spot >>> 8;
                if (weight == 0) continue;
                long x = (key >>> 24) - 0x8000, z = (key >>> 8 & 0xFFFF) - 0x8000;
                var sum = sums.computeIfAbsent(Math.floorDiv(x, CELL) << 32 | Math.floorDiv(z, CELL) & 0xFFFFFFFFL,
                        ignored -> new long[4]);
                sum[0] += weight;
                sum[1] += weight * x;
                sum[2] += weight * (key & 0xFF);
                sum[3] += weight * z;
            }
            cells = sums.values().stream().map(sum -> new Cell(new Vec3((double) sum[1] / sum[0] + .5,
                    (double) sum[2] / sum[0] + 1, (double) sum[3] / sum[0] + .5), (int) sum[0])).toList();
        }
        return cells;
    }

    /** Those burrows are known on, or none when the map knows none of them. */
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
