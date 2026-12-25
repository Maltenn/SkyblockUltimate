package io.github.maltenn.skyblockultimate.api.track;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.time.Duration;

/**
 * Persistent trackers, one set per SkyBlock profile (the service behind every "per hour" and
 * "this session" readout). A tracker handle stays valid when the profile changes; it then reads
 * and writes the new profile's counters.
 */
@Experimental
public interface Trackers {
    /** A gap between additions longer than this pauses the active-time clock. */
    Duration IDLE_AFTER = Duration.ofMinutes(3);

    /** The tracker with this id, created on first use. */
    Tracker tracker(Id id);

    /**
     * The same for what belongs to the Minecraft account and not to a SkyBlock profile, such as progress in a Hypixel
     * lobby, where the last profile says nothing. It stays the same through profile switches.
     */
    @Experimental
    default Tracker account(Id id) {
        throw new UnsupportedOperationException("No trackers per account here");
    }

    /** Whether the player has paused everything counted with {@link Tracker#count}. Never survives a restart of the game. */
    @Experimental
    default boolean paused() {
        return false;
    }

    /** Pauses or goes on, only when the player asks for it. */
    @Experimental
    default void setPaused(boolean paused) {}

    /** Runs after every pause and every going on. Hand the result to {@code context.own(...)}. */
    @Experimental
    default Subscription onPause(Runnable listener) {
        return () -> {};
    }
}
