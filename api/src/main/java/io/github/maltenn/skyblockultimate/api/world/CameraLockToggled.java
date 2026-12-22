package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;

/** Player toggle request from "key" or "command". */
@Experimental
public record CameraLockToggled(String source) implements Event {
}
