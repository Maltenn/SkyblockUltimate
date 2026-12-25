package io.github.maltenn.skyblockultimate.platform.terrain;

import io.github.maltenn.skyblockultimate.core.terrain.TerrainBook;
import io.netty.buffer.Unpooled;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.DeflaterOutputStream;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunkSection;

/** Writes an island's file as the mod did before 2026-12-25: sections and light of a chunk compressed in one. */
public final class OldTerrainFile {
    private static final String NOW = "2/";

    private OldTerrainFile() {}

    /** Whether the file is packed as it is now. */
    public static boolean current(Path file) throws IOException {
        return header(file).startsWith(NOW);
    }

    /** Returns how many chunks were written. The world has to be the one the file belongs to, or one like it. */
    public static int rewrite(Path file, ClientLevel level) throws IOException {
        String header = header(file);
        if (!header.startsWith(NOW)) throw new IOException("Not a file of today: " + header);
        var now = new TerrainBook(System.currentTimeMillis() + 1);
        try (var in = Files.newInputStream(file)) {
            if (!now.read(in, header)) throw new IOException("Not readable: " + header);
        }
        var old = new TerrainBook(0);
        for (var chunk : now.around(0, 0, Integer.MAX_VALUE, (x, z) -> true)) {
            old.put(new TerrainBook.Chunk(chunk.x(), chunk.z(), chunk.seen(), chunk.sample(), pack(level, chunk.data())));
        }
        try (var out = Files.newOutputStream(file)) {
            old.write(out, header.substring(NOW.length()));
        }
        return old.size();
    }

    private static String header(Path file) throws IOException {
        try (var in = new DataInputStream(Files.newInputStream(file))) {
            in.readInt();
            in.readInt();
            return in.readUTF();
        }
    }

    private static byte[] pack(ClientLevel level, byte[] packed) throws IOException {
        var slots = new FarColumn.Slot[TerrainCodec.slots(packed)];
        for (int i = 0; i < slots.length; i++) slots[i] = TerrainCodec.unpack(level, packed, i);
        var buffer = new FriendlyByteBuf(Unpooled.buffer(1 << 14));
        try {
            for (int i = 1; i < slots.length - 1; i++) new LevelChunkSection(slots[i].states(), slots[i].biomes()).write(buffer);
            for (var slot : slots) write(buffer, slot.block());
            boolean sky = slots[0].sky() != null;
            buffer.writeBoolean(sky);
            if (sky) for (var slot : slots) write(buffer, slot.sky());
            var out = new ByteArrayOutputStream();
            try (var deflater = new DeflaterOutputStream(out)) {
                deflater.write(buffer.array(), 0, buffer.readableBytes());
            }
            return out.toByteArray();
        } finally {
            buffer.release();
        }
    }

    private static void write(FriendlyByteBuf buffer, DataLayer layer) {
        if (layer.isDefinitelyHomogenous()) {
            buffer.writeByte(layer.get(0, 0, 0));
        } else {
            buffer.writeByte(-1);
            buffer.writeBytes(layer.getData());
        }
    }
}
