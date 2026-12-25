package io.github.maltenn.skyblockultimate.platform.terrain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.Lifecycle;
import io.github.maltenn.skyblockultimate.core.terrain.TerrainBook;
import io.netty.buffer.Unpooled;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.zip.DeflaterOutputStream;
import net.minecraft.SharedConstants;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class TerrainCodecTest {
    private static final String OLD = "4000/0123abcd/minecraft:overworld/-4/2";
    private static final long VISIT = 1_000_000;
    private static PalettedContainerFactory factory;

    @BeforeAll
    static void vanilla() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var biomes = new MappedRegistry<Biome>(Registries.BIOME, Lifecycle.stable());
        for (var key : List.of(Biomes.PLAINS, Biomes.DESERT)) biomes.register(key, biome(), RegistrationInfo.BUILT_IN);
        biomes.freeze();
        factory = PalettedContainerFactory.create(biomes);
    }

    private static Biome biome() {
        return new Biome.BiomeBuilder().hasPrecipitation(false).temperature(1).downfall(0)
                .specialEffects(new BiomeSpecialEffects.Builder().waterColor(0x3F76E4).build())
                .mobSpawnSettings(MobSpawnSettings.EMPTY).generationSettings(BiomeGenerationSettings.EMPTY).build();
    }

    /** As the mod wrote a chunk before 2026-12-25: two sections, light for four, all compressed in one. */
    private static byte[] old(boolean sky) throws Exception {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        var ground = new LevelChunkSection(factory);
        ground.setBlockState(3, 4, 5, Blocks.OAK_PLANKS.defaultBlockState());
        ground.setBlockState(1, 15, 2, Blocks.WATER.defaultBlockState());
        ground.write(buffer);
        new LevelChunkSection(factory).write(buffer);
        buffer.writeByte(0);
        var torch = new DataLayer();
        torch.set(3, 5, 5, 14);
        buffer.writeByte(-1);
        buffer.writeBytes(torch.getData());
        buffer.writeByte(0).writeByte(0);
        buffer.writeBoolean(sky);
        if (sky) buffer.writeByte(0).writeByte(7).writeByte(15).writeByte(15);
        var out = new ByteArrayOutputStream();
        try (var deflater = new DeflaterOutputStream(out)) {
            deflater.write(buffer.array(), 0, buffer.readableBytes());
        }
        return out.toByteArray();
    }

    private static byte[] file(TerrainBook.Chunk... chunks) throws Exception {
        var book = new TerrainBook(0);
        for (var chunk : chunks) book.put(chunk);
        var out = new ByteArrayOutputStream();
        book.write(out, OLD);
        return out.toByteArray();
    }

    @Test
    void groundOfTheOldPackingIsKept() throws Exception {
        byte[] file = file(new TerrainBook.Chunk(-7, 9, 500, new byte[] {4}, old(true)),
                new TerrainBook.Chunk(1, 1, 600, new byte[] {5}, old(false)),
                new TerrainBook.Chunk(2, 2, 600, new byte[] {6}, new byte[] {1, 2, 3}),
                new TerrainBook.Chunk(3, 3, 600, new byte[] {7}, old(true)));
        var book = new TerrainBook(VISIT);
        assertFalse(book.read(new ByteArrayInputStream(file), "2/" + OLD));
        var now = new TerrainBook.Chunk(3, 3, VISIT + 1, new byte[] {8}, new byte[] {9});
        book.put(now);
        assertTrue(TerrainCodec.readOld(book, new ByteArrayInputStream(file), "2/" + OLD, VISIT, factory, 2));

        assertEquals(3, book.size(), "all but the damaged one");
        assertEquals(now, book.get(3, 3), "seen in this visit");
        assertTrue(book.dirty(), "the file is written anew");
        var kept = book.get(-7, 9);
        assertEquals(500, kept.seen());
        assertEquals(4, kept.sample()[0]);
        assertTrue(TerrainCodec.sound(kept.data(), 4));
        assertTrue(TerrainCodec.solid(kept.data(), 1));
        assertFalse(TerrainCodec.solid(kept.data(), 2));
        var ground = TerrainCodec.unpack(factory, true, kept.data(), 1);
        assertEquals(Blocks.OAK_PLANKS.defaultBlockState(), ground.states().get(3, 4, 5));
        assertEquals(Blocks.WATER.defaultBlockState(), ground.states().get(1, 15, 2));
        assertTrue(ground.states().get(0, 0, 0).isAir());
        assertTrue(ground.biomes().get(0, 0, 0).is(Biomes.PLAINS));
        assertEquals(14, ground.block().get(3, 5, 5));
        assertEquals(0, ground.block().get(3, 6, 5));
        assertEquals(7, ground.sky().get(0, 0, 0));
        assertEquals(15, TerrainCodec.unpack(factory, true, kept.data(), 3).sky().get(8, 8, 8));
        assertNull(TerrainCodec.unpack(factory, false, book.get(1, 1).data(), 1).sky());
    }

    @Test
    void groundOfOtherBlocksStartsAnew() throws Exception {
        var book = new TerrainBook(VISIT);
        byte[] file = file(new TerrainBook.Chunk(1, 1, 600, new byte[] {5}, old(true)));
        assertFalse(TerrainCodec.readOld(book, new ByteArrayInputStream(file), "2/4001/0123abcd/minecraft:overworld/-4/2", VISIT, factory, 2));
        assertEquals(0, book.size());
        assertFalse(book.dirty());
    }
}
