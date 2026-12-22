package io.github.maltenn.skyblockultimate.api.render;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import java.util.Objects;

/**
 * Local drawing under the HUD. Glow stays at the edges and items stay outside
 * the middle 60% of the width. Nothing flashes. Client thread only.
 */
@Experimental
public interface ScreenEffects {
    /** Starts hidden. The newest visible open handle wins. Send whole steps,
     * the renderer eases changes over half a second. */
    Handle glow();

    @Experimental
    interface Handle extends Subscription {
        /** Use Glow.NONE to reveal the previous handle. */
        void set(Glow glow);
    }

    @Experimental
    record Glow(Tone tone, int percent) {
        public static final Glow NONE = new Glow(Tone.ACCENT, 0);

        public Glow {
            Objects.requireNonNull(tone);
            percent = Math.clamp(percent, 0, 60);
        }
    }

    @Experimental
    record Drift(String itemId, int count, double seconds) {
        public Drift {
            Objects.requireNonNull(itemId);
            count = Math.clamp(count, 1, 24);
            seconds = Double.isNaN(seconds) ? 1 : Math.clamp(seconds, 1, 5);
        }
    }

    /** Replace any previous drift with one pass of falling items. */
    void drift(Drift drift);

    /** Cancel pending and running drifts. */
    void clear();

    default boolean available() { return false; }
}
