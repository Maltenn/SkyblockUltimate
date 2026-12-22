package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;

/** Client-thread suppression of the player's mouse turn only. Cannot set rotation or add input. */
@Experimental
public interface CameraInput {
    /** Own one request, merged with other open requests until closed. */
    Handle lock(Lock lock);

    /** Whether the platform hook is present and healthy. */
    default boolean available() { return false; }

    /** Whether mouse turning was suppressed last tick, false in screens or after release. */
    default boolean locked() { return false; }

    /** A suppression request. Closing it removes only this owner's contribution. */
    @Experimental
    interface Handle extends Subscription {
        /** Replace this request without changing the player's rotation. */
        void set(Lock lock);
    }

    /** Axes to suppress and whether opening a non-chat menu releases the lock. */
    @Experimental
    record Lock(boolean yaw, boolean pitch, boolean releaseOnMenu) {
        /** Leave both mouse deltas untouched. */
        public static final Lock NONE = new Lock(false, false, false);

        /** Whether either axis is suppressed. */
        public boolean active() { return yaw || pitch; }
    }
}
