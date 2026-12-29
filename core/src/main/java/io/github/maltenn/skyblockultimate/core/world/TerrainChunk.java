package io.github.maltenn.skyblockultimate.core.world;

import static io.github.maltenn.skyblockultimate.core.world.TerrainCodes.*;

import java.nio.ByteBuffer;
import java.util.Arrays;

/**
 * Where a player can stand in one chunk: for every column its floors from the bottom up, each with the height of the
 * feet, the room above and what it is. Nothing else about the blocks is kept. Never changes.
 */
final class TerrainChunk {
    /** Kinds of floor. STEPS is ground that goes up by a whole block without a jump. */
    static final byte GROUND = 0, STEPS = 1, WET = 2, SWIM = 3, CLIMB = 4;
    /** Sixteenths a body needs above its feet. */
    static final int BODY = 29;
    private static final int SKY = 32 * 16, MOST = 32_000;

    static final TerrainChunk EMPTY = new TerrainChunk(new short[257], new short[0], new short[0], new byte[0]);

    /** Floors of a column lie together: first[column] until first[column + 1], column = x + 16 * z. */
    private final short[] first;
    /** Both in sixteenths of a block. */
    private final short[] feet, room;
    private final byte[] kind;

    private TerrainChunk(short[] first, short[] feet, short[] room, byte[] kind) {
        this.first = first;
        this.feet = feet;
        this.room = room;
        this.kind = kind;
    }

    int size() { return feet.length; }
    int first(int column) { return first[column]; }
    int feet(int floor) { return feet[floor]; }
    int room(int floor) { return room[floor]; }
    byte kind(int floor) { return kind[floor]; }

    /**
     * @param lowest the lowest section, in sections
     * @param sections 4096 codes each with x fastest, then z, then y; null for one without blocks
     */
    static TerrainChunk of(int lowest, byte[][] sections) {
        var made = new Maker();
        int height = sections.length * 16, bottom = lowest * 16;
        byte[] column = new byte[height + 2];
        for (int at = 0; at < 256; at++) {
            made.first[at] = (short) made.count;
            for (int s = 0; s < sections.length; s++) {
                byte[] section = sections[s];
                for (int y = 0; y < 16; y++) column[s * 16 + y] = section == null ? 0 : section[at + 256 * y];
            }
            made.column(column, height, bottom);
        }
        made.first[256] = (short) made.count;
        return made.done();
    }

    private static final class Maker {
        final short[] first = new short[257];
        short[] feet = new short[1024], room = new short[1024];
        byte[] kind = new byte[1024];
        int count;

        void column(byte[] codes, int height, int bottom) {
            for (int y = 0; y < height; y++) {
                int code = codes[y];
                if (code == LADDER) {
                    add(codes, height, bottom, y, y * 16, CLIMB);
                } else if (code == WATER) {
                    // Deep water is swum on top. What is one block deep is waded through on the ground below.
                    boolean top = codes[y + 1] != WATER;
                    boolean deep = y > 0 && (codes[y - 1] == WATER || codes[y - 1] == FREE);
                    if (top && deep) add(codes, height, bottom, y, y * 16 + 8, SWIM);
                } else if (code > 0) {
                    int next = codes[y + 1];
                    if (next == LADDER || next == WATER && codes[y + 2] == WATER) continue;
                    // A fence reaches into the block above it.
                    if (code > 16 && code != STAIR && closes(next)) continue;
                    byte as = next == WATER ? WET : code == STAIR ? STEPS : GROUND;
                    add(codes, height, bottom, y + (code > 16 && code != STAIR ? 2 : 1), y * 16 + (code == STAIR ? 16 : code), as);
                }
            }
        }

        /** @param from the first block above that could be in the way of a body */
        private void add(byte[] codes, int height, int bottom, int from, int at, byte as) {
            int end = from;
            while (end < height && !closes(codes[end]) && end * 16 - at < SKY) end++;
            int space = end >= height ? SKY : Math.min(SKY, end * 16 - at);
            if (space < BODY || count == MOST) return;
            if (count == feet.length) {
                feet = Arrays.copyOf(feet, count * 2);
                room = Arrays.copyOf(room, count * 2);
                kind = Arrays.copyOf(kind, count * 2);
            }
            feet[count] = (short) (at + bottom * 16);
            room[count] = (short) space;
            kind[count++] = as;
        }

        TerrainChunk done() {
            if (count == 0) return EMPTY;
            return new TerrainChunk(first, Arrays.copyOf(feet, count), Arrays.copyOf(room, count), Arrays.copyOf(kind, count));
        }
    }

    private static boolean closes(int code) { return code != FREE && code != WATER && code != LADDER; }

    boolean same(TerrainChunk other) {
        return Arrays.equals(first, other.first) && Arrays.equals(feet, other.feet) && Arrays.equals(room, other.room)
                && Arrays.equals(kind, other.kind);
    }

    int bytes() { return 2 + 256 + 5 * size(); }

    /** Kinds of data lie together, heights as the difference to the column before: that packs well. */
    void write(ByteBuffer out) {
        out.putShort((short) size());
        for (int c = 0; c < 256; c++) out.put((byte) (first[c + 1] - first[c]));
        int[] last = new int[256];
        for (int part = 0; part < 2; part++) {
            for (int c = 0; c < 256; c++) {
                for (int f = first[c], n = 0; f < first[c + 1]; f++, n++) {
                    out.put((byte) (feet[f] - last[n] >> 8 * part));
                    last[n] = feet[f];
                }
            }
            Arrays.fill(last, 0);
        }
        for (short r : room) out.put((byte) (r >> 8));
        for (short r : room) out.put((byte) r);
        out.put(kind);
    }

    /** @throws RuntimeException for anything that {@link #write} did not make */
    static TerrainChunk read(ByteBuffer in) {
        int size = in.getShort();
        if (size < 0 || size > MOST) throw new IllegalArgumentException("floors");
        short[] first = new short[257];
        for (int c = 0; c < 256; c++) first[c + 1] = (short) (first[c] + (in.get() & 255));
        if (first[256] != size) throw new IllegalArgumentException("columns");
        if (size == 0) return EMPTY;
        byte[] low = new byte[size], high = new byte[size], kind = new byte[size];
        in.get(low).get(high);
        short[] feet = new short[size], room = new short[size];
        int[] last = new int[256];
        for (int c = 0; c < 256; c++) {
            for (int f = first[c], n = 0; f < first[c + 1]; f++, n++) {
                feet[f] = (short) (last[n] + (short) (high[f] << 8 | low[f] & 255));
                last[n] = feet[f];
            }
        }
        in.get(high).get(low).get(kind);
        for (int f = 0; f < size; f++) {
            room[f] = (short) (high[f] << 8 | low[f] & 255);
            if (kind[f] < 0 || kind[f] > CLIMB) throw new IllegalArgumentException("kind");
        }
        return new TerrainChunk(first, feet, room, kind);
    }
}
