package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;

/** Platform release. The reason is currently "menu" and may expand. */
@Experimental
public record CameraLockReleased(String reason) implements Event {
}
