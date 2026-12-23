package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;

/** An allowed pickup click on a container's own slot, before local prediction. Observation only. */
@Experimental
public record MenuClick(int slot, int button, long atMillis) implements Event {}
