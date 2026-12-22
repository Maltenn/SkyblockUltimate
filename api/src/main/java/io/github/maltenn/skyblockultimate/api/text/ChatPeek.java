package io.github.maltenn.skyblockultimate.api.text;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;

/** Preferences for reading chat in play. Client thread only. Only player input can open it. */
@Experimental
public interface ChatPeek {
    /** The most recently applied or updated live handle wins. */
    Handle apply(Config config);

    default boolean available() { return false; }
    default boolean open() { return false; }

    @Experimental
    interface Handle extends Subscription {
        void set(Config config);
    }

    @Experimental
    record Config(String mode, boolean scroll) {
        public Config {
            if (!"hold".equals(mode) && !"toggle".equals(mode)) {
                throw new IllegalArgumentException("Unknown chat peek mode: " + mode);
            }
        }
    }
}
