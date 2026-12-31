package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import java.util.List;

/**
 * A line from the crosshair to a mob in sight. Its near end shows even when a wall hides the far one, so a line to a
 * mob behind a wall would give away where it is.
 */
final class CrosshairLine {
    private final Mobs mobs;
    private final VisibleBlocks blocks;

    CrosshairLine(FeatureContext context) {
        mobs = context.service(Mobs.class);
        blocks = context.service(VisibleBlocks.class);
    }

    void add(List<Shape> shapes, Box mob, int color) {
        if (inSight(mob)) shapes.add(new Shape.Lead(mob.center(), color));
    }

    /** Whether no block stands between the player's eyes and the middle or the head of a mob. */
    boolean inSight(Box mob) {
        var feet = mobs.player().orElse(null);
        if (feet == null) return false;
        var middle = mob.center();
        // The head counts too: over a fence or a slab it is all there is to see.
        double head = Math.max(0, (mob.max().y() - mob.min().y()) / 2 - .2);
        return blocks.clearTo(feet, middle) || blocks.clearTo(feet, middle.add(0, head, 0));
    }
}
