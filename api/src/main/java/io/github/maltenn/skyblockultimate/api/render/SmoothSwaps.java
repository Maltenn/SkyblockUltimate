package io.github.maltenn.skyblockultimate.api.render;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;

/** Client-thread picture timing for predicted transfers. No input or inventory changes. */
@Experimental
public interface SmoothSwaps {
    int MIN = 60;
    int MAX = 720;

    /** How an icon travels: {@code GLIDE} slows down at the end, {@code SOFT} also starts slowly, {@code EVEN} keeps its speed,
     * {@code SPRING} goes a little too far and settles. */
    @Experimental
    enum Curve {
        GLIDE, SOFT, EVEN, SPRING;

        /** Part of the way done after this part of the time, 0 to 1 at both ends. */
        public float at(float time) {
            float left = 1 - Math.clamp(time, 0, 1);
            return switch (this) {
                case GLIDE -> 1 - left * left;
                case SOFT -> left > 0.5f ? 2 * (1 - left) * (1 - left) : 1 - 2 * left * left;
                case EVEN -> 1 - left;
                case SPRING -> 1 - left * left * (2.2f * left - 1.2f);
            };
        }
    }

    /** Newest open handle wins. Zero suspends motion, including during reduced motion. */
    Handle show(int millis);

    default boolean available() { return false; }

    static int normalize(int millis) {
        return millis == 0 ? 0 : Math.clamp(millis, MIN, MAX);
    }

    @Experimental
    interface Handle extends Subscription {
        void set(int millis);

        default void curve(Curve curve) {}
    }
}
