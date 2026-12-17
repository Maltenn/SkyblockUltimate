package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/** Vanilla crosshair block, never through walls. The registry id and integer block corner. */
@Experimental
public record TargetBlock(String block, Vec3 position) {
}
