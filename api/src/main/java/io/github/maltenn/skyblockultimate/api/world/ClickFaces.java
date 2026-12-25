package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;

/**
 * Crosshair access to the block at its integer corner while a dying mob is in front.
 *
 * @param inView how much of its faces is in sight and in reach, ignoring the mob, in ten-thousandths of a full face
 * @param open how much of that the mob leaves free
 * @param patches the free parts just in front of the faces: convex, with exact edges, corners in order
 */
@Experimental
public record ClickFaces(Vec3 corner, int inView, int open, List<List<Vec3>> patches) {
    public ClickFaces {
        patches = patches.stream().map(List::copyOf).toList();
    }
}
