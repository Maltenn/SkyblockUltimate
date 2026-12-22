package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;

/**
 * Crosshair access to the block at its integer corner while a dying mob is in front.
 * inView counts visible face cells within reach ignoring the mob, open counts those
 * still reachable, and patches are flat boxes on the faces covering the open cells.
 */
@Experimental
public record ClickFaces(Vec3 corner, int inView, int open, List<Box> patches) {
    public ClickFaces {
        patches = List.copyOf(patches);
    }
}
