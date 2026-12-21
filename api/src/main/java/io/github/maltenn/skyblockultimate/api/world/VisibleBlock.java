package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/** Integer block corner and matching totals in the six adjacent faces and all 26 neighbours. */
@Experimental
public record VisibleBlock(String block, Vec3 position, int faces, int neighbours) {}
