package io.github.maltenn.skyblockultimate.api.render;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;

/** Vanilla HUD drawing only, on the client thread. Newest open request wins, including updates. */
@Experimental
public interface HudFixes {
    @Experimental
    record View(boolean center, boolean back, boolean steady, boolean compact, boolean front) {
        public View(boolean center, boolean back, boolean steady, boolean compact) {
            this(center, back, steady, compact, false);
        }
    }

    @Experimental
    interface Handle extends Subscription {
        void set(View view);
    }

    Handle show(View view);

    /** Whether both HUD mixins are present and no draw adjustment has failed. */
    boolean available();
}
