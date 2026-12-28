package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;

/**
 * Draws small figures of our own in the world, such as a guide that walks ahead of the player. A figure is only a picture on
 * this player's screen: the server never hears of it, and nothing can be clicked. Obtain it with
 * {@code context.service(Figures.class)} and keep the handle with {@code context.own(...)}. Client thread only.
 */
@Experimental
public interface Figures {
    /** Adds a figure. It is not drawn before its first {@link Handle#pose}. */
    Handle add(FigureModel model);

    @Experimental
    interface Handle extends Subscription {
        /**
         * Where the figure is and how it holds itself from this tick on. The game draws several frames in a tick, so it
         * moves there from the pose before; a step of more than eight blocks is taken at once. Blocks in front hide it.
         */
        void pose(FigurePose pose);

        /** Draws it no longer, until the next {@link #pose}, which starts at its place. */
        void hide();
    }
}
