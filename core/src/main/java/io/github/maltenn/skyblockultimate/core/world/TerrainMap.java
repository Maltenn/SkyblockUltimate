package io.github.maltenn.skyblockultimate.core.world;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * The ground of one island as far as the game has loaded it, on this visit or an earlier one: only where a player can
 * stand ({@link TerrainChunk}), so nothing hidden can be read out of it. Used on the background worker alone, but for
 * {@link #version}.
 */
final class TerrainMap {
    /** Chunks from the middle of the map, and how many are kept. */
    static final int EDGE = 256, LIMIT = 6000;
    private static final int MAGIC = 0x53425554, FORMAT = 1, MOST_BYTES = 64 << 20;

    private final Map<Integer, TerrainChunk> chunks = new HashMap<>();
    private TerrainChunk[] grid = new TerrainChunk[0];
    private int minX, minZ, width, depth;
    private long floors;
    /** Changes with every chunk that is not as it was. */
    private volatile long version;
    private volatile int count;
    long saved;

    long version() { return version; }
    /** Chunks known. For any thread. */
    int size() { return count; }
    long floors() { return floors; }

    static int key(int x, int z) { return x + EDGE << 16 | z + EDGE; }
    static boolean fits(int x, int z) { return x >= -EDGE && x < EDGE && z >= -EDGE && z < EDGE; }

    void put(int x, int z, TerrainChunk next) {
        if (!fits(x, z)) return;
        int key = key(x, z);
        var before = chunks.get(key);
        if (before != null ? before.same(next) : chunks.size() >= LIMIT) return;
        chunks.put(key, next);
        floors += next.size() - (before == null ? 0 : before.size());
        if (!inside(x, z)) lay(x, z);
        grid[x - minX + width * (z - minZ)] = next;
        count = chunks.size();
        version++;
    }

    /** What an earlier visit knew, where this one did not look yet. */
    void take(TerrainMap before) {
        before.chunks.forEach((key, chunk) -> {
            if (!chunks.containsKey(key)) put((key >> 16) - EDGE, (key & 0xffff) - EDGE, chunk);
        });
        saved = version;
    }

    private boolean inside(int x, int z) { return x >= minX && z >= minZ && x < minX + width && z < minZ + depth; }

    /** Room for this chunk too, and some more around it. */
    private void lay(int x, int z) {
        int x1 = x - 4, z1 = z - 4, x2 = x + 5, z2 = z + 5;
        if (width > 0) {
            x1 = Math.min(x1, minX);
            z1 = Math.min(z1, minZ);
            x2 = Math.max(x2, minX + width);
            z2 = Math.max(z2, minZ + depth);
        }
        minX = x1;
        minZ = z1;
        width = x2 - x1;
        depth = z2 - z1;
        grid = new TerrainChunk[width * depth];
        chunks.forEach((key, chunk) -> grid[(key >> 16) - EDGE - minX + width * ((key & 0xffff) - EDGE - minZ)] = chunk);
    }

    /** Null when it was never loaded. */
    TerrainChunk chunk(int x, int z) { return inside(x, z) ? grid[x - minX + width * (z - minZ)] : null; }

    byte[] encode() {
        var packed = new ByteArrayOutputStream(1 << 16);
        var deflater = new Deflater(6);
        try (var out = new DeflaterOutputStream(packed, deflater, 1 << 13)) {
            out.write(ByteBuffer.allocate(12).putInt(MAGIC).putInt(FORMAT).putInt(chunks.size()).array());
            for (var entry : new TreeMap<>(chunks).entrySet()) {
                var one = ByteBuffer.allocate(8 + entry.getValue().bytes());
                one.putInt(entry.getKey()).putInt(entry.getValue().bytes());
                entry.getValue().write(one);
                out.write(one.array());
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        } finally {
            deflater.end();
        }
        return packed.toByteArray();
    }

    /** Null when the content is damaged or from another version. The pack format brings its own checksum. */
    static TerrainMap decode(byte[] bytes) {
        try (var in = new InflaterInputStream(new ByteArrayInputStream(bytes))) {
            var head = ByteBuffer.wrap(in.readNBytes(12));
            if (head.getInt() != MAGIC || head.getInt() != FORMAT) return null;
            var map = new TerrainMap();
            long left = MOST_BYTES;
            for (int count = head.getInt(); count > 0; count--) {
                var one = ByteBuffer.wrap(in.readNBytes(8));
                int key = one.getInt(), size = one.getInt(), x = (key >> 16) - EDGE, z = (key & 0xffff) - EDGE;
                if (size < 0 || (left -= size) < 0 || !fits(x, z)) return null;
                map.put(x, z, TerrainChunk.read(ByteBuffer.wrap(in.readNBytes(size))));
            }
            // Reads the checksum at the end too.
            if (in.read() >= 0) return null;
            map.version = 0;
            return map;
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }
}
