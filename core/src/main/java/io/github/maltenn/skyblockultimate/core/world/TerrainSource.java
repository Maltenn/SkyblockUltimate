package io.github.maltenn.skyblockultimate.core.world;

import java.util.function.Supplier;

/** The chunks the game shows right now, read by the platform for {@link TerrainSurvey}. Client thread only. */
public interface TerrainSource {
    /** False without a world or when reading does not work. */
    boolean available();

    /** The chunk the player is in, and how many around it can be loaded. */
    int chunkX();
    int chunkZ();
    int radius();

    /** The lowest section of the world, in sections. */
    int lowest();

    /**
     * Copies one chunk, which has to be quick. What comes back does the slow part and is called once, on another thread:
     * 4096 {@link TerrainCodes} for every section, x fastest, then z, then y, null for one without blocks.
     *
     * @return null when the chunk is not loaded
     */
    Supplier<byte[][]> copy(int x, int z);
}
