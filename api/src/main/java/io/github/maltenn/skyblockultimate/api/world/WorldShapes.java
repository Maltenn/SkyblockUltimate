package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.List;

/**
 * Draws shapes in the world. Obtain it with {@code context.service(WorldShapes.class)}; keep the
 * returned handle with {@code context.own(...)} so the shapes go away when the feature stops.
 * Shapes are drawn only on SkyBlock and are cleared from view on a world change by their owner.
 */
@Experimental
public interface WorldShapes {
    /** Adds a group of shapes, drawn until the handle is closed. */
    Handle add(List<? extends Shape> shapes);

    /** A group of shapes that can be replaced in one step, for example to follow a moving mob. */
    interface Handle extends Subscription {
        /** Marks this group as one kind of waypoint. Untagged groups (null) keep their own look. */
        default void category(String category) {}

        /** Theme outlines and labels for a visible target. Always keep them behind walls. */
        default void visibleTarget(Tone tone) {}

        /**
         * For a group that follows mobs or players: no waypoint look the player picks shows it through walls.
         */
        default void living() {}

        /** Replaces the group's shapes; an empty list hides it. */
        void set(List<? extends Shape> shapes);
    }
}
