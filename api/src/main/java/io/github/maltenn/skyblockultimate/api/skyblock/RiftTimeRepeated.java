package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;

/** An unchanged Rift reading, so observers can distinguish a paused clock from a missing bar. */
@Experimental
public record RiftTimeRepeated(long seconds) implements Event {}
