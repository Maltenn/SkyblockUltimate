package io.github.maltenn.skyblockultimate.api.presence;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;

/**
 * Writes only to the local Discord app, never to the game server. Activities must never
 * disclose information about other players. All calls belong on the client thread.
 */
@Experimental
public interface RichPresence {
    /** Shows an activity until closed. The most recently shown or updated handle wins. */
    Handle show(PresenceActivity activity);

    /** An owned activity. */
    @Experimental
    interface Handle extends Subscription {
        /** Replaces the activity and brings it to the front. */
        void set(PresenceActivity activity);

        /** Releases this activity. The last release starts a short grace period. */
        @Override void close();
    }

    /** Current connection state. */
    default PresenceStatus status() { return PresenceStatus.OFF; }

    /** Session start in epoch seconds, retained across gaps shorter than ten minutes. */
    default long sessionStartEpochSecond() { return 0; }

    /** Resets connection backoff and rejection. */
    default void retry() {}

    /** Quotes plain text for a widget template. */
    static String literal(String text) { return text.replace("{", "{{}"); }
}
