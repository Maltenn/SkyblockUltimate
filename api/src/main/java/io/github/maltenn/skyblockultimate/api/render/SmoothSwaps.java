package io.github.maltenn.skyblockultimate.api.render;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;

/** Client-thread picture timing for predicted transfers. No input or inventory changes. */
@Experimental
public interface SmoothSwaps {
    int MIN = 60;
    int MAX = 720;

    /** Newest open handle wins. Zero suspends motion, including during reduced motion. */
    Handle show(int millis);

    default boolean available() { return false; }

    static int normalize(int millis) {
        return millis == 0 ? 0 : Math.clamp(millis, MIN, MAX);
    }

    @Experimental
    interface Handle extends Subscription {
        void set(int millis);
    }
}
