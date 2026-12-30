package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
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
         * Says what a fixed colour of this group means. It is drawn as it is; only with the player's colour-blind
         * safe colours does the tone's colour take its place, with the same alpha. For good, soon and bad, not for a
         * colour that names a thing. A colour the player picked in a setting is another one and stays.
         * @param rgb the colour, {@code RRGGBB}; an alpha is ignored
         */
        default void meaning(int rgb, Tone tone) {}

        /**
         * For a group that follows mobs or players: no waypoint look the player picks shows it through walls.
         */
        default void living() {}

        /**
         * Draws this group the way the player chose in {@code mark}, a setting made by {@link MarkStyle}: without a name
         * its labels, icons and tags are left out, and without a choice through walls nothing of it shows there. Hand over
         * the outline and the name every time, through walls where that is allowed. Words that say more than what the thing is, such as a time or an answer, go into
         * a group of their own. Lines and guides stay as they are.
         */
        default void style(Setting<String> mark) {}

        /** Replaces the group's shapes; an empty list hides it. */
        void set(List<? extends Shape> shapes);

        /**
         * As {@link #set(List)}, with words that are drawn only with the player's colour-blind safe colours. For
         * marks that nothing but their colour tells apart.
         */
        default void set(List<? extends Shape> shapes, List<Shape.Label> words) {
            set(shapes);
        }
    }
}
