package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.Map;
import java.util.Set;

/** Client-thread observations before rendering limits. Close the watch to release its ids. */
@Experimental
public interface Sounds {
    Subscription watch(Set<String> ids);

    boolean available();

    /**
     * Quiet exact positional sound ids until closed. Zero mutes, otherwise the longest
     * gap wins and allows one play per id per gap. Mute overrides every gap.
     * Ids are lower-cased and default to the minecraft namespace.
     * @throws IllegalArgumentException for blank ids or gaps outside 0..600000 milliseconds
     */
    default Subscription quiet(Map<String, Integer> gapMsById) { return () -> {}; }

    /** Plays stopped since startup across these ids, normalised as in {@link #quiet}. */
    default long quieted(Set<String> ids) { return 0; }

    /** Whether the playback hook is installed and quieting has not failed. */
    default boolean quietAvailable() { return false; }
}
