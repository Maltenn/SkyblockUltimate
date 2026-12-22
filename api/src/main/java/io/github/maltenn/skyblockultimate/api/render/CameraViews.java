package io.github.maltenn.skyblockultimate.api.render;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;

/**
 * Changes only which view the player's own perspective key goes to next on SkyBlock.
 * Never changes the view by itself, moves the camera or sends anything. Client thread only.
 */
@Experimental
public interface CameraViews {
    @Experimental
    enum View { FRONT, BACK }

    /** The newest open request wins. Updating a request renews its priority. */
    Handle skip(View view);

    /** Whether the platform's perspective key hook is working. */
    default boolean available() { return false; }

    @Experimental
    interface Handle extends Subscription {
        void set(View view);

        @Override
        void close();
    }
}
