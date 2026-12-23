package io.github.maltenn.skyblockultimate.api.text;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;

/** Client-only chat motion. The most recent open request owns both transitions. */
@Experimental
public interface ChatMotion {
    Handle apply(boolean messages, boolean opening, int millis);

    @Experimental
    interface Handle extends Subscription {
        void set(boolean messages, boolean opening, int millis);
    }
}
