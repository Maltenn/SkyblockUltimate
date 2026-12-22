package io.github.maltenn.skyblockultimate.api.hud;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;

/** Chooses which saved layout our HUD draws. Never sends anything or adds input. */
@Experimental
public interface HudLayer {
    /** Applies the configuration until closed. The most recently set open handle wins. */
    Handle apply(Config config);

    /** Whether the client registered the key mapping, even if unbound. */
    default boolean available() { return false; }

    /** Whether our HUD showed the held layout as of the last client tick. */
    default boolean shown() { return false; }

    /** Owns one selection of the saved HUD layout. */
    @Experimental
    interface Handle extends Subscription {
        /** Updates this selection and makes it current. */
        void set(Config config);

        /** Restores the previous selection, disabling the layer if none remain. */
        @Override
        void close();
    }

    /**
     * Controls local HUD selection only.
     * @param key hold or toggle
     * @param replace hide ordinary cards without held overrides, preserving warnings
     */
    @Experimental
    record Config(String key, boolean replace) {
        /** Rejects unknown key modes. */
        public Config {
            if (!"hold".equals(key) && !"toggle".equals(key)) {
                throw new IllegalArgumentException("Expected hold or toggle");
            }
        }
    }
}
