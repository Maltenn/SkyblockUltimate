package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Map;

/** Positions are block corners. True means prismarine, which alone doesn't prove a link. */
record CreeperRoom(Vec3 centre, boolean centreFromBody, Vec3 base, Map<Vec3, Boolean> endpoints) {
    CreeperRoom {
        endpoints = Map.copyOf(endpoints);
    }
}
