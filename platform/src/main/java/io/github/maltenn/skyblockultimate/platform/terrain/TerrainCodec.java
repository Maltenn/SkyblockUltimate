package io.github.maltenn.skyblockultimate.platform.terrain;

import io.github.maltenn.skyblockultimate.core.terrain.TerrainBook;
import io.netty.buffer.Unpooled;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.function.IntFunction;
import java.util.zip.CRC32;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.lighting.LevelLightEngine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Packs a column as the game's own network format does, plus its light. That format uses block
 * numbers, so {@link #header} names the blocks and biomes they stand for. Blocks, biomes and light
 * only: no signs, heads, chests or anything else that carries text or names.
 */
final class TerrainCodec {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static final int MOST = 1 << 20;
    /** Starts the header: how a column is packed. Files from before 2026-12-25 have no such number. */
    private static final String PACKING = "2/";
    private static final int MOST_OLD = 1 << 23;
    /** Marks and end of one slot. */
    private static final int ENTRY = 5;
    private static final int AIR = 1, SEEN = 2, DEFLATED = 4;
    /** Compressing fewer bytes than this gains nothing. */
    private static final int SMALL = 64;
    private static final int LEVEL = 4;
    private static final VarHandle INT = MethodHandles.byteArrayViewVarHandle(int[].class, ByteOrder.BIG_ENDIAN);
    /** Most light is the same all over a section. One layer for each level serves them all; nobody writes to them. */
    private static final DataLayer[] FLAT = new DataLayer[16];
    private static final ThreadLocal<Unpacker> UNPACKER = ThreadLocal.withInitial(Unpacker::new);

    static {
        for (int level = 0; level < FLAT.length; level++) FLAT[level] = new Flat(level);
    }

    private static final class Flat extends DataLayer {
        Flat(int level) {
            super(level);
        }

        /** The game's own would fill this layer, which other threads are reading. */
        @Override
        public byte[] getData() {
            return copy().getData();
        }
    }

    private TerrainCodec() {}

    static String header(Level level) {
        var sum = new CRC32();
        for (Block block : BuiltInRegistries.BLOCK) {
            add(sum, BuiltInRegistries.BLOCK.getKey(block) + "#" + block.getStateDefinition().getPossibleStates().size());
        }
        var biomes = level.registryAccess().lookupOrThrow(Registries.BIOME);
        for (var biome : biomes) add(sum, String.valueOf(biomes.getKey(biome)));
        return PACKING + SharedConstants.getCurrentVersion().dataVersion().version() + "/" + HexFormat.of().toHexDigits(sum.getValue(), 8)
                + "/" + level.dimension().identifier() + "/" + level.getMinSectionY() + "/" + level.getSectionsCount();
    }

    private static void add(CRC32 sum, String text) {
        sum.update(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        sum.update('\n');
    }

    /**
     * The light of a column as the game drops it, with the gaps the server leaves out filled. Client thread.
     * A layer the server sent in this frame is still written to by the engine, so what is not the same all
     * over is copied: a few layers at the surface, the rest share {@link #FLAT}.
     */
    static DataLayer[] light(LevelLightEngine engine, LightLayer layer, int x, int z, int bottom, int count) {
        var layers = new DataLayer[count];
        var listener = engine.getLayerListener(layer);
        for (int i = 0; i < count; i++) {
            var live = listener.getDataLayerData(SectionPos.of(x, bottom + i, z));
            if (live == null) continue;
            int flat = flat(live);
            layers[i] = flat >= 0 ? FLAT[flat] : live.copy();
        }
        if (layer == LightLayer.BLOCK) {
            for (int i = 0; i < count; i++) if (layers[i] == null) layers[i] = FLAT[0];
            return layers;
        }
        // Sky light the server leaves out is that of the lowest layer above it, or full day.
        DataLayer below = FLAT[15], above = null;
        for (int i = count - 1; i >= 0; i--) {
            if (layers[i] != null) {
                above = layers[i];
                continue;
            }
            // Worked out only where a gap follows: most layers have another one below.
            if (above != null) below = lowest(above);
            above = null;
            layers[i] = below;
        }
        return layers;
    }

    private static DataLayer lowest(DataLayer above) {
        int flat = flat(above);
        if (flat >= 0) return FLAT[flat];
        byte[] from = above.getData();
        byte[] to = new byte[DataLayer.SIZE];
        for (int y = 0; y < 16; y++) System.arraycopy(from, 0, to, y * 128, 128);
        return new DataLayer(to);
    }

    /** The one level a layer has everywhere, or -1. */
    private static int flat(DataLayer layer) {
        if (layer.isDefinitelyHomogenous()) return layer.get(0, 0, 0);
        byte[] data = layer.getData();
        int first = data[0] & 15;
        if ((data[0] >> 4 & 15) != first) return -1;
        for (byte two : data) if (two != data[0]) return -1;
        return first;
    }

    /**
     * Packs a column so that each slot can be read alone: the number of slots, then for each one its marks
     * and where it ends, then the slots. Compressed one by one they take no more room than all in one.
     */
    static byte[] pack(FarColumn column) {
        return pack(column.slots(), column::slot);
    }

    private static byte[] pack(int count, IntFunction<FarColumn.Slot> slots) {
        var raw = new FriendlyByteBuf(Unpooled.buffer(1 << 13));
        var body = new ByteArrayOutputStream(1 << 13);
        var index = java.nio.ByteBuffer.allocate(1 + count * ENTRY);
        var deflater = new Deflater(LEVEL, true);
        byte[] part = new byte[1 << 12];
        try {
            index.put((byte) count);
            for (int i = 0; i < count; i++) {
                var slot = slots.apply(i);
                raw.clear();
                int marks = 0;
                if (slot.states() != null) {
                    slot.states().write(raw);
                    slot.biomes().write(raw);
                    if (!slot.solid()) marks |= AIR;
                }
                int block = write(raw, slot.block());
                raw.writeBoolean(slot.sky() != null);
                int sky = slot.sky() == null ? 0 : write(raw, slot.sky());
                // Dark all over is inside the ground or a cave, and there is nothing to build in clear air.
                if (sky != 0 && ((marks & AIR) == 0 || sky != 15) || slot.sky() == null && block != 0) marks |= SEEN;
                byte[] from = raw.array();
                int length = raw.readableBytes();
                if (length < SMALL) {
                    body.write(from, raw.arrayOffset(), length);
                } else {
                    marks |= DEFLATED;
                    deflater.reset();
                    deflater.setInput(from, raw.arrayOffset(), length);
                    deflater.finish();
                    while (!deflater.finished()) body.write(part, 0, deflater.deflate(part));
                }
                index.put((byte) marks).putInt(body.size());
            }
        } finally {
            deflater.end();
            raw.release();
        }
        byte[] packed = Arrays.copyOf(index.array(), index.capacity() + body.size());
        System.arraycopy(body.toByteArray(), 0, packed, index.capacity(), body.size());
        return packed;
    }

    /**
     * Adds a file from before 2026-12-25, packed anew, so that nobody has to walk an island again. The book is
     * dirty afterwards and the next save writes it as it is packed now. A damaged chunk is left out. Chunks
     * already seen in this visit win. Returns false when the file was made for other blocks.
     */
    static boolean readOld(TerrainBook into, InputStream in, String header, long visit, PalettedContainerFactory factory,
            int sections) throws IOException {
        var old = new TerrainBook(visit);
        if (!old.read(in, header.substring(PACKING.length()))) return false;
        for (var chunk : old.around(0, 0, Integer.MAX_VALUE, (x, z) -> into.get(x, z) == null)) {
            try {
                into.put(new TerrainBook.Chunk(chunk.x(), chunk.z(), chunk.seen(), chunk.sample(), repack(factory, sections, chunk.data())));
            } catch (DataFormatException | RuntimeException e) {
                LOG.debug("A chunk of the old packing is damaged", e);
            }
        }
        return true;
    }

    /** All in one: the sections with their counts, then the block light of every slot, then the sky light if there is any. */
    private static byte[] repack(PalettedContainerFactory factory, int sections, byte[] old) throws DataFormatException {
        var out = new ByteArrayOutputStream(old.length * 4);
        var inflater = new Inflater();
        try {
            inflater.setInput(old);
            byte[] part = new byte[1 << 13];
            while (!inflater.finished()) {
                int read = inflater.inflate(part);
                if (read == 0 && !inflater.finished() || out.size() > MOST_OLD) throw new DataFormatException("Damaged");
                out.write(part, 0, read);
            }
        } finally {
            inflater.end();
        }
        var buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(out.toByteArray()));
        var ground = new LevelChunkSection[sections];
        for (int i = 0; i < sections; i++) {
            ground[i] = new LevelChunkSection(factory);
            ground[i].read(buffer);
        }
        var block = readOld(buffer, sections + 2);
        var sky = buffer.readBoolean() ? readOld(buffer, sections + 2) : null;
        return pack(sections + 2, i -> {
            var section = i == 0 || i == sections + 1 ? null : ground[i - 1];
            return new FarColumn.Slot(section != null && !section.hasOnlyAir(), section == null ? null : section.getStates(),
                    section == null ? null : section.getBiomes(), block[i], sky == null ? null : sky[i]);
        });
    }

    private static DataLayer[] readOld(FriendlyByteBuf buffer, int count) {
        var layers = new DataLayer[count];
        for (int i = 0; i < count; i++) layers[i] = read(buffer);
        return layers;
    }

    /** Returns the level of a flat layer, or -1. */
    private static int write(FriendlyByteBuf buffer, DataLayer layer) {
        int flat = flat(layer);
        buffer.writeByte(flat);
        if (flat < 0) buffer.writeBytes(layer.getData());
        return flat;
    }

    static int slots(byte[] packed) {
        return packed[0] & 255;
    }

    /** False when a section has only air. */
    static boolean solid(byte[] packed, int slot) {
        return (packed[1 + slot * ENTRY] & AIR) == 0;
    }

    /** Whether daylight gets into it, or any light in a world without a sky. */
    static boolean seen(byte[] packed, int slot) {
        return (packed[1 + slot * ENTRY] & SEEN) != 0;
    }

    private static int end(byte[] packed, int slot) {
        return slot < 0 ? 0 : (int) INT.get(packed, 2 + slot * ENTRY);
    }

    /** Whether the index makes sense; what is inside the slots is covered by the file's checksum. */
    static boolean sound(byte[] packed, int slots) {
        int start = 1 + slots * ENTRY;
        if (packed.length < start || slots(packed) != slots) return false;
        for (int i = 0; i < slots; i++) if (end(packed, i) < end(packed, i - 1)) return false;
        return start + end(packed, slots - 1) == packed.length;
    }

    /** Any thread. A damaged slot is air in daylight. */
    static FarColumn.Slot unpack(Level level, byte[] packed, int slot) {
        return unpack(level.palettedContainerFactory(), level.dimensionType().hasSkyLight(), packed, slot);
    }

    static FarColumn.Slot unpack(PalettedContainerFactory factory, boolean skyLight, byte[] packed, int slot) {
        int start = 1 + slots(packed) * ENTRY + end(packed, slot - 1);
        int length = 1 + slots(packed) * ENTRY + end(packed, slot) - start;
        boolean ground = slot > 0 && slot < slots(packed) - 1;
        boolean solid = ground && solid(packed, slot);
        try {
            byte[] from = packed;
            if ((packed[1 + slot * ENTRY] & DEFLATED) != 0) {
                var unpacker = UNPACKER.get();
                length = unpacker.inflate(packed, start, length);
                from = unpacker.out;
                start = 0;
            }
            var buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(from, start, length));
            PalettedContainer<BlockState> states = null;
            PalettedContainer<Holder<Biome>> biomes = null;
            if (ground) {
                states = factory.createForBlockStates();
                states.read(buffer);
                biomes = factory.createForBiomes();
                biomes.read(buffer);
            }
            var block = read(buffer);
            return new FarColumn.Slot(solid, states, biomes, block, buffer.readBoolean() ? read(buffer) : null);
        } catch (DataFormatException | RuntimeException e) {
            LOG.debug("A remembered section is damaged", e);
            return new FarColumn.Slot(solid, ground ? factory.createForBlockStates() : null, ground ? factory.createForBiomes() : null,
                    FLAT[0], skyLight ? FLAT[15] : null);
        }
    }

    private static DataLayer read(FriendlyByteBuf buffer) {
        byte level = buffer.readByte();
        if (level >= 0) return FLAT[level & 15];
        byte[] data = new byte[DataLayer.SIZE];
        buffer.readBytes(data);
        return new DataLayer(data);
    }

    /** Chunk workers unpack too, so each thread keeps its own. */
    private static final class Unpacker {
        private final Inflater inflater = new Inflater(true);
        private byte[] out = new byte[1 << 14];

        int inflate(byte[] packed, int start, int length) throws DataFormatException {
            inflater.reset();
            inflater.setInput(packed, start, length);
            int size = 0;
            while (true) {
                size += inflater.inflate(out, size, out.length - size);
                if (inflater.finished()) return size;
                if (size < out.length || size > MOST) throw new DataFormatException("Damaged");
                out = Arrays.copyOf(out, out.length * 2);
            }
        }
    }

    /** One byte for each of 16 blocks per section, 0 for air: enough to tell two maps apart. */
    static byte[] sample(LevelChunkSection[] sections) {
        byte[] sample = new byte[sections.length * 16];
        for (int s = 0; s < sections.length; s++) if (!sections[s].hasOnlyAir()) sample(sample, s * 16, sections[s].getStates());
        return sample;
    }

    static byte[] sample(FarColumn column) {
        byte[] sample = new byte[(column.slots() - 2) * 16];
        for (int i = 1; i < column.slots() - 1; i++) if (column.solid(i)) sample(sample, (i - 1) * 16, column.slot(i).states());
        return sample;
    }

    private static void sample(byte[] sample, int from, PalettedContainer<BlockState> states) {
        for (int i = 0; i < 16; i++) {
            var state = states.get((i & 3) * 4 + 2, i * 7 & 15, (i >> 2) * 4 + 1);
            if (!state.isAir()) sample[from + i] = (byte) (1 + BuiltInRegistries.BLOCK.getId(state.getBlock()) % 255);
        }
    }
}
