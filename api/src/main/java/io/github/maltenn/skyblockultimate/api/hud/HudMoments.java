package io.github.maltenn.skyblockultimate.api.hud;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;

/**
 * Something the player just did, shown large for a moment and gone by itself: a level that lifts out of the
 * experience bar, a best hit that lands beside the crosshair. Never a warning, and never the only place where
 * something is said. The mod decides how it is drawn, keeps it off the crosshair and leaves it out behind
 * menus; with Reduce motion on it stands still. Client thread only.
 */
@Experimental
public interface HudMoments {
    /** Shows it now, or after the one of the same kind that is still up. What waits too long is dropped. */
    void show(Moment moment);

    /** What happened, which decides the place and the look. */
    @Experimental
    enum Kind {
        /** A new level: from the old number to the new one, over the experience bar. */
        LEVEL_UP,
        /** The player's best hit: its number, beside the crosshair. */
        BEST_HIT
    }

    /**
     * One moment.
     *
     * @param label the few words under the number, for example {@code Farming}
     * @param before the number until now, or empty
     * @param after the number that is shown large
     */
    @Experimental
    record Moment(Kind kind, String label, String before, String after) {
        public Moment {
            Objects.requireNonNull(kind);
            Objects.requireNonNull(label);
            Objects.requireNonNull(before);
            if (after.isEmpty()) {
                throw new IllegalArgumentException("a moment needs its number");
            }
        }
    }
}
