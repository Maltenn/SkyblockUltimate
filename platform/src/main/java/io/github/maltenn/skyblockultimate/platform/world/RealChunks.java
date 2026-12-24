package io.github.maltenn.skyblockultimate.platform.world;

import net.minecraft.world.level.chunk.ChunkSource;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Which chunks the server is showing right now. Mods that keep far chunks (Bobby and its forks) answer
 * "loaded" for ground from an earlier visit, through chunk classes of their own. That ground may be
 * out of date, so a feature must not judge anything by it: here it counts as not loaded.
 */
public final class RealChunks {
    private RealChunks() {}

    public static boolean has(ChunkSource chunks, int x, int z) {
        var chunk = chunks.getChunk(x, z, ChunkStatus.FULL, false);
        return chunk != null && chunk.getClass() == LevelChunk.class;
    }
}
