package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;

/**
 * A level line of cells from a crosshair hit, nearest first, holding only what the player can see.
 *
 * @param block registry id of the aimed block
 * @param target its integer corner
 * @param side the aimed face, a lowercase vanilla direction
 * @param collect true while sneaking: the cells are blocks like the aimed one, else free cells in front of it
 * @param covered the line may go on where the player cannot see, or into an unloaded chunk
 * @param shape as in {@link FacePlane}
 */
@Experimental
public record BlockLine(String block, Vec3 target, String side, boolean collect, List<Vec3> cells, boolean covered,
        List<Box> shape) {
    public BlockLine {
        cells = List.copyOf(cells);
        shape = List.copyOf(shape);
    }
}
