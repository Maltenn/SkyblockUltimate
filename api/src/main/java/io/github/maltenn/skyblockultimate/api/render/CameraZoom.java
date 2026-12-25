package io.github.maltenn.skyblockultimate.api.render;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;

/**
 * Narrows only the drawn field of view and scales the player's own mouse delta.
 * Cannot set rotation, move the player or add input. Client thread only.
 */
@Experimental
public interface CameraZoom {
    /** Enables zoom until closed. The most recently applied or updated handle wins. */
    Handle apply(Config config);

    /** Whether the field of view and wheel hooks are available. */
    default boolean available() { return false; }

    /** Whether zoom is held or latched. */
    default boolean zoomed() { return false; }

    /** Magnification drawn last frame, returning to one after release. */
    default double magnification() { return 1.0; }

    /** Requested magnification before easing, for widgets and rules. */
    default double target() { return magnification(); }

    /** Last session-mode level, or zero if none was chosen since launch. */
    default double sessionLevel() { return 0; }

    /** Keeps a released level across feature activations without saving it to disk. */
    default void rememberSession(double level) {}

    /** An owned zoom configuration. */
    @Experimental
    interface Handle extends Subscription {
        /** Replaces this configuration while open. */
        void set(Config config);

        /** Withdraws this configuration. */
        @Override
        void close();
    }

    /**
     * @param mode hold, toggle or smart
     * @param start initial magnification, 2 to 16
     * @param step wheel factor, 1.05 to 2
     * @param transitionMillis easing time, 0 (instant) to 1000
     * @param mouse scaled, cinematic or vanilla
     * @param scroll whether the wheel adjusts zoom
     * @param hideHand whether the hand and what it holds are left out while zoomed
     */
    @Experimental
    record Config(String mode, double start, double step, int transitionMillis, String mouse, boolean scroll,
            boolean hideHand) {
        /** With the hand drawn as usual. */
        public Config(String mode, double start, double step, int transitionMillis, String mouse, boolean scroll) {
            this(mode, start, step, transitionMillis, mouse, scroll, false);
        }

        /** Rejects unknown modes and out-of-range numbers. */
        public Config {
            if (!"hold".equals(mode) && !"toggle".equals(mode) && !"smart".equals(mode)) {
                throw new IllegalArgumentException("Unknown zoom mode");
            }
            if (!"scaled".equals(mouse) && !"cinematic".equals(mouse) && !"vanilla".equals(mouse)) {
                throw new IllegalArgumentException("Unknown mouse mode");
            }
            if (!(start >= 2 && start <= 16 && step >= 1.05 && step <= 2)
                    || transitionMillis < 0 || transitionMillis > 1000) {
                throw new IllegalArgumentException("Zoom settings out of range");
            }
        }

        /** Copies this configuration with a new starting magnification. */
        public Config withStart(double level) {
            return new Config(mode, level, step, transitionMillis, mouse, scroll, hideHand);
        }
    }
}
