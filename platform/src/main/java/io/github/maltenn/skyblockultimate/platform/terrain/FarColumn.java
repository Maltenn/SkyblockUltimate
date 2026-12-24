package io.github.maltenn.skyblockultimate.platform.terrain;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.ticks.LevelChunkTicks;

/**
 * Remembered ground of one chunk with its light, from one section below the world to one above.
 * Nothing in it changes once it is made, so chunk workers may read it.
 */
record FarColumn(int x, int z, LevelChunk chunk, DataLayer[] block, DataLayer[] sky) {
    /** Without block entities: the game does not draw those this far away. */
    static LevelChunk chunk(Level level, ChunkPos pos, LevelChunkSection[] sections) {
        return new Remembered(level, pos, sections);
    }

    /** Never handed to game logic, and never changed. */
    static final class Remembered extends LevelChunk {
        Remembered(Level level, ChunkPos pos, LevelChunkSection[] sections) {
            super(level, pos, UpgradeData.EMPTY, new LevelChunkTicks<>(), new LevelChunkTicks<>(), 0L, sections, null, null);
        }

        @Override
        public BlockState setBlockState(BlockPos pos, BlockState state, int flags) {
            return null;
        }
    }
}
