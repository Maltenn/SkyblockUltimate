package io.github.maltenn.skyblockultimate.core.world;

/** What a block says about itself for the map of the ground: how high it can be stood on, 1 to 24 sixteenths, or one of these. */
public final class TerrainCodes {
    public static final int FREE = 0, STAIR = 25, WATER = -1, LADDER = -2, HARM = -3;
    /** In the way, and nothing to stand on. */
    public static final int SOLID = -4;

    private TerrainCodes() {}
}
