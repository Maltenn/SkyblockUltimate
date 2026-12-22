package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;

/**
 * Visible placement cells for a crosshair hit. Block is the registry id, target the integer
 * block corner and side the lowercase vanilla direction. Air cell corners start with the
 * aimed cell, then run nearest to farthest from the eyes. Partial means a cell or ray limit
 * stopped the walk. Covered means something in front hid the next face, so there may be more; it says
 * nothing about what is hidden. Shape holds the aimed block's boxes from 0 to 1 inside its cell, at most
 * {@link #MAX_SHAPE}, and is empty for a full cube.
 */
@Experimental
public record FacePlane(String block, Vec3 target, String side, List<Vec3> cells, boolean partial, boolean covered,
        List<Box> shape) {
    public static final int MAX_SHAPE = 6;

    public FacePlane(String block, Vec3 target, String side, List<Vec3> cells, boolean partial) {
        this(block, target, side, cells, partial, false, List.of());
    }

    public FacePlane {
        cells = List.copyOf(cells);
        shape = List.copyOf(shape);
    }
}
