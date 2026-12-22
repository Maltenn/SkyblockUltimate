package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.BlockArea;

enum HubGround {
    VALID, INVALID, UNKNOWN;

    static HubGround check(BlockArea area) {
        if (area == null || area.sizeX() != 1 || area.sizeY() != 2 || area.sizeZ() != 1) return UNKNOWN;
        if (!area.ids().getFirst().equals("minecraft:grass_block")) return INVALID;
        String above = area.ids().getLast();
        return switch (above) {
            case "minecraft:air", "minecraft:short_grass", "minecraft:tall_grass", "minecraft:fern",
                    "minecraft:dandelion", "minecraft:spruce_fence" -> VALID;
            default -> above.endsWith("_leaves") ? VALID : INVALID;
        };
    }
}
