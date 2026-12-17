package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;

/** Observed on the client thread when playback starts, including sounds dropped by local render limits. */
@Experimental
public record SoundHeard(String id, float pitch, float volume, Vec3 position, boolean relative,
        long atMillis) implements Event {}
