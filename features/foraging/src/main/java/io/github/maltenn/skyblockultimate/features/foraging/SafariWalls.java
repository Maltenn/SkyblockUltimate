package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Breakable walls and Rockmite mounds of one visit, by what the player has seen: a wall counts as broken, and a mound as
 * there or gone, only once nothing stands between the player and its place.
 */
final class SafariWalls {
    private static final double SIGHT = 40;
    /** Fixed places from CritterMod (MIT), see {@code safari_walls.LICENSE.txt}. The wiki has five and three as well. */
    static final List<Vec3> SNOOZLE = List.of(new Vec3(-126, 39, 74), new Vec3(-114, 39, 87), new Vec3(-70, 39, 68),
            new Vec3(-96, 40, 17), new Vec3(-95, 40, 42));
    static final List<Vec3> TROODON = List.of(new Vec3(-104, 80, -95), new Vec3(-131, 78, -61), new Vec3(-109, 89, -27));

    private final VisibleBlocks sight;
    private final Set<Vec3> broken = new HashSet<>();
    private final Set<Vec3> mounds = new LinkedHashSet<>();

    SafariWalls(VisibleBlocks sight) { this.sight = sight; }

    void reset() {
        broken.clear();
        mounds.clear();
    }

    void look(List<Vec3> walls, Vec3 feet) {
        for (var wall : walls) {
            if (!broken.contains(wall) && sees(feet, wall.add(.5, .5, .5))) broken.add(wall);
        }
    }

    /** @param drawn every mound the game draws near the player, also one behind a wall */
    void mounds(List<Vec3> drawn, Vec3 feet) {
        for (var mound : drawn) if (!mounds.contains(mound) && sees(feet, mound)) mounds.add(mound);
        mounds.removeIf(mound -> !drawn.contains(mound) && sees(feet, mound));
    }

    List<Vec3> left(List<Vec3> walls) {
        var left = new ArrayList<>(walls);
        left.removeAll(broken);
        return left;
    }

    int mounds() { return mounds.size(); }

    private boolean sees(Vec3 feet, Vec3 point) {
        return feet.distanceTo(point) <= SIGHT && sight.clearTo(feet, point);
    }
}
