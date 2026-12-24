package io.github.maltenn.skyblockultimate.platform.terrain;

import io.netty.buffer.Unpooled;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HexFormat;
import java.util.zip.CRC32;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;
import net.minecraft.SharedConstants;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.lighting.LevelLightEngine;

/**
 * Packs a column as the game's own network format does, plus its light. That format uses block
 * numbers, so {@link #header} names the blocks and biomes they stand for. Blocks, biomes and light
 * only: no signs, heads, chests or anything else that carries text or names.
 */
final class TerrainCodec {
    private static final int MOST = 1 << 23;

    private TerrainCodec() {}

    static String header(Level level) {
        var sum = new CRC32();
        for (Block block : BuiltInRegistries.BLOCK) {
            add(sum, BuiltInRegistries.BLOCK.getKey(block) + "#" + block.getStateDefinition().getPossibleStates().size());
        }
        var biomes = level.registryAccess().lookupOrThrow(Registries.BIOME);
        for (var biome : biomes) add(sum, String.valueOf(biomes.getKey(biome)));
        return SharedConstants.getCurrentVersion().dataVersion().version() + "/" + HexFormat.of().toHexDigits(sum.getValue(), 8)
                + "/" + level.dimension().identifier() + "/" + level.getMinSectionY() + "/" + level.getSectionsCount();
    }

    private static void add(CRC32 sum, String text) {
        sum.update(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        sum.update('\n');
    }

    /** Reads the light of a column before the game drops it, and fills the gaps the server leaves out. */
    static DataLayer[] light(LevelLightEngine engine, LightLayer layer, int x, int z, int bottom, int count) {
        var layers = new DataLayer[count];
        var listener = engine.getLayerListener(layer);
        for (int i = 0; i < count; i++) {
            var data = listener.getDataLayerData(SectionPos.of(x, bottom + i, z));
            if (data != null) layers[i] = data.copy();
        }
        if (layer == LightLayer.BLOCK) {
            for (int i = 0; i < count; i++) if (layers[i] == null) layers[i] = new DataLayer();
            return layers;
        }
        // Sky light the server leaves out is that of the lowest layer above it, or full day.
        DataLayer below = new DataLayer(15);
        for (int i = count - 1; i >= 0; i--) {
            if (layers[i] == null) layers[i] = below;
            else below = lowest(layers[i]);
        }
        return layers;
    }

    private static DataLayer lowest(DataLayer above) {
        if (above.isDefinitelyHomogenous()) return above;
        byte[] from = above.getData();
        byte[] to = new byte[DataLayer.SIZE];
        for (int y = 0; y < 16; y++) System.arraycopy(from, 0, to, y * 128, 128);
        return new DataLayer(to);
    }

    static byte[] pack(LevelChunkSection[] sections, DataLayer[] block, DataLayer[] sky) {
        var buffer = new FriendlyByteBuf(Unpooled.buffer(1 << 14));
        try {
            for (var section : sections) section.write(buffer);
            write(buffer, block);
            buffer.writeBoolean(sky != null);
            if (sky != null) write(buffer, sky);
            byte[] raw = new byte[buffer.readableBytes()];
            buffer.readBytes(raw);
            var deflater = new Deflater(Deflater.BEST_SPEED);
            try {
                deflater.setInput(raw);
                deflater.finish();
                var out = new ByteArrayOutputStream(raw.length / 4 + 64);
                byte[] part = new byte[1 << 13];
                while (!deflater.finished()) out.write(part, 0, deflater.deflate(part));
                return out.toByteArray();
            } finally {
                deflater.end();
            }
        } finally {
            buffer.release();
        }
    }

    private static void write(FriendlyByteBuf buffer, DataLayer[] layers) {
        for (var layer : layers) {
            if (layer.isDefinitelyHomogenous()) {
                buffer.writeByte(layer.get(0, 0, 0));
            } else {
                buffer.writeByte(-1);
                buffer.writeBytes(layer.getData());
            }
        }
    }

    static FarColumn unpack(Level level, int x, int z, byte[] packed) throws IOException {
        var inflater = new Inflater();
        var out = new ByteArrayOutputStream(packed.length * 4);
        try {
            inflater.setInput(packed);
            byte[] part = new byte[1 << 13];
            while (!inflater.finished()) {
                int read = inflater.inflate(part);
                if (read == 0 && !inflater.finished() || out.size() > MOST) throw new IOException("Damaged chunk");
                out.write(part, 0, read);
            }
        } catch (DataFormatException e) {
            throw new IOException(e);
        } finally {
            inflater.end();
        }
        var buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(out.toByteArray()));
        var sections = new LevelChunkSection[level.getSectionsCount()];
        for (int i = 0; i < sections.length; i++) {
            sections[i] = new LevelChunkSection(level.palettedContainerFactory());
            sections[i].read(buffer);
        }
        var block = read(buffer, sections.length + 2);
        var sky = buffer.readBoolean() ? read(buffer, sections.length + 2) : null;
        return new FarColumn(x, z, FarColumn.chunk(level, new ChunkPos(x, z), sections), block, sky);
    }

    private static DataLayer[] read(FriendlyByteBuf buffer, int count) {
        var layers = new DataLayer[count];
        for (int i = 0; i < count; i++) {
            byte level = buffer.readByte();
            if (level >= 0) {
                layers[i] = new DataLayer(level);
            } else {
                byte[] data = new byte[DataLayer.SIZE];
                buffer.readBytes(data);
                layers[i] = new DataLayer(data);
            }
        }
        return layers;
    }

    /** One byte for each of 16 blocks per section, 0 for air: enough to tell two maps apart. */
    static byte[] sample(LevelChunkSection[] sections) {
        byte[] sample = new byte[sections.length * 16];
        for (int s = 0; s < sections.length; s++) {
            if (sections[s].hasOnlyAir()) continue;
            for (int i = 0; i < 16; i++) {
                var state = sections[s].getBlockState((i & 3) * 4 + 2, i * 7 & 15, (i >> 2) * 4 + 1);
                if (!state.isAir()) sample[s * 16 + i] = (byte) (1 + BuiltInRegistries.BLOCK.getId(state.getBlock()) % 255);
            }
        }
        return sample;
    }
}
