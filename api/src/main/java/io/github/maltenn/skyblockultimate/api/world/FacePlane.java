package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;

/**
 * Visible placement cells for a crosshair hit. Block is the registry id, target the integer
 * block corner and side the lowercase vanilla direction. Air cell corners start with the
 * aimed cell, then run nearest to farthest from the eyes. Partial means a cell or ray limit
 * stopped the walk.
 */
@Experimental
public record FacePlane(String block, Vec3 target, String side, List<Vec3> cells, boolean partial) {
    public FacePlane {
        cells = List.copyOf(cells);
    }
}
