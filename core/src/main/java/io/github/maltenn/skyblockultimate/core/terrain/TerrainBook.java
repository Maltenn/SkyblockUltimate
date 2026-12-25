package io.github.maltenn.skyblockultimate.core.terrain;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;
import java.util.zip.CheckedInputStream;
import java.util.zip.CheckedOutputStream;

/**
 * The remembered chunks of one place, packed. Safe to use from the client and the writer thread.
 * Each chunk keeps a small sample of its blocks: when most chunks the server sends in a visit no
 * longer look like what an earlier visit left, the map was replaced and all old chunks go.
 */
public final class TerrainBook {
    /** One chunk. {@code sample} has one byte per probed block, 0 for air. */
    public record Chunk(int x, int z, long seen, byte[] sample, byte[] data) {
        long key() { return TerrainBook.key(x, z); }
    }

    public static final int MOST = 4096;
    public static final long MAX_AGE = 45L * 24 * 60 * 60 * 1000;
    private static final long REFRESH = 24L * 60 * 60 * 1000;
    private static final int MAGIC = 0x53425554;
    private static final int VERSION = 1;
    private static final int MAX_DATA = 1 << 21;
    private static final int COMPARED = 12;
    private static final int SOLID = 8;

    private final Map<Long, Chunk> chunks = new HashMap<>();
    private final long visit;
    private int compared;
    private int changed;
    private boolean dirty;
    private long revision;

    /** @param visit when this visit began, in milliseconds */
    public TerrainBook(long visit) {
        this.visit = visit;
    }

    private static long key(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }

    /**
     * Returns what the book now holds. A chunk that looks as it did keeps its bytes and is no reason to
     * write the file again, unless it was last seen a day ago or more: the file forgets by age.
     */
    public synchronized Chunk put(Chunk chunk) {
        Chunk old = chunks.get(chunk.key());
        boolean same = old != null && Arrays.equals(old.data, chunk.data);
        if (same) chunk = new Chunk(chunk.x, chunk.z, chunk.seen, old.sample, old.data);
        if (!same || chunk.seen - old.seen > REFRESH) dirty = true;
        chunks.put(chunk.key(), chunk);
        trim();
        revision++;
        return chunk;
    }

    /** A file with more than {@link #MOST} chunks could not be read again. */
    private void trim() {
        int over = chunks.size() - MOST;
        if (over <= 0) return;
        List<Chunk> oldest = over == 1
                ? List.of(chunks.values().stream().min(Comparator.comparingLong(Chunk::seen)).orElseThrow())
                : chunks.values().stream().sorted(Comparator.comparingLong(Chunk::seen)).limit(over).toList();
        for (Chunk chunk : oldest) chunks.remove(chunk.key());
    }

    public synchronized Chunk get(int x, int z) {
        return chunks.get(key(x, z));
    }

    public synchronized int size() {
        return chunks.size();
    }

    /** Goes up when a chunk was added or dropped. */
    public synchronized long revision() {
        return revision;
    }

    @FunctionalInterface
    public interface Spot {
        boolean test(int x, int z);
    }

    /** Remembered chunks in a square around a chunk, nearest first, where {@code wanted} says so. */
    public synchronized List<Chunk> around(int x, int z, int radius, Spot wanted) {
        List<Chunk> near = new ArrayList<>();
        for (Chunk chunk : chunks.values()) {
            if (Math.abs(chunk.x - x) <= radius && Math.abs(chunk.z - z) <= radius && wanted.test(chunk.x, chunk.z)) near.add(chunk);
        }
        if (near.size() < 2) return near;
        near.sort(Comparator.comparingLong(c -> square(c.x - x) + square(c.z - z)));
        return near;
    }

    private static long square(long value) {
        return value * value;
    }

    /**
     * The server sent this chunk. Returns true when that showed the map to be a different one: every
     * chunk of an earlier visit is gone then and must leave the view.
     */
    public synchronized boolean arrived(int x, int z, byte[] sample) {
        Chunk old = get(x, z);
        if (old == null || old.seen >= visit) return false;
        int solid = 0, same = 0;
        for (int i = 0; i < Math.min(sample.length, old.sample.length); i++) {
            if (sample[i] == 0 && old.sample[i] == 0) continue;
            solid++;
            if (sample[i] == old.sample[i]) same++;
        }
        if (solid < SOLID) return false;
        compared++;
        if (same * 10 < solid * 6) changed++;
        if (compared < COMPARED || changed * 2 <= compared) return false;
        chunks.values().removeIf(c -> c.seen < visit);
        compared = changed = 0;
        dirty = true;
        revision++;
        return true;
    }

    /** Whether something changed since the last {@link #write}. */
    public synchronized boolean dirty() {
        return dirty;
    }

    /** @param header what the packed blocks mean; another header makes the file unreadable */
    public void write(OutputStream out, String header) throws IOException {
        List<Chunk> all;
        synchronized (this) {
            all = List.copyOf(chunks.values());
            dirty = false;
        }
        var sum = new CheckedOutputStream(new BufferedOutputStream(out, 1 << 16), new CRC32());
        var to = new DataOutputStream(sum);
        to.writeInt(MAGIC);
        to.writeInt(VERSION);
        to.writeUTF(header);
        to.writeInt(all.size());
        for (Chunk chunk : all) {
            to.writeInt(chunk.x);
            to.writeInt(chunk.z);
            to.writeLong(chunk.seen);
            to.writeInt(chunk.sample.length);
            to.write(chunk.sample);
            to.writeInt(chunk.data.length);
            to.write(chunk.data);
        }
        to.flush();
        to.writeLong(sum.getChecksum().getValue());
        to.flush();
    }

    /**
     * Adds what an earlier visit wrote; chunks already seen in this visit win. Nothing is added when
     * the file is damaged. Returns false when it was made for other blocks and can be replaced.
     */
    public boolean read(InputStream in, String header) throws IOException {
        var sum = new CheckedInputStream(new BufferedInputStream(in, 1 << 16), new CRC32());
        var from = new DataInputStream(sum);
        if (from.readInt() != MAGIC || from.readInt() != VERSION || !from.readUTF().equals(header)) return false;
        int count = from.readInt();
        if (count < 0 || count > MOST) throw new IOException("Too many chunks: " + count);
        List<Chunk> read = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            read.add(new Chunk(from.readInt(), from.readInt(), from.readLong(), bytes(from), bytes(from)));
        }
        long expected = sum.getChecksum().getValue();
        if (from.readLong() != expected) throw new IOException("Checksum does not match");
        synchronized (this) {
            for (Chunk chunk : read) {
                // A clock that was wrong must not make a chunk count as part of this visit.
                if (chunk.seen < visit && visit - chunk.seen <= MAX_AGE) chunks.putIfAbsent(chunk.key(), chunk);
            }
            trim();
            revision++;
        }
        return true;
    }

    private static byte[] bytes(DataInputStream from) throws IOException {
        int length = from.readInt();
        if (length < 0 || length > MAX_DATA) throw new IOException("Bad length: " + length);
        byte[] bytes = new byte[length];
        from.readFully(bytes);
        return bytes;
    }
}
