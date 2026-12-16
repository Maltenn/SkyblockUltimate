package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;

/** One detector segment, including repeats at potentially different positions. */
@Experimental
public record TreasureDistance(double meters) implements Event {
}
