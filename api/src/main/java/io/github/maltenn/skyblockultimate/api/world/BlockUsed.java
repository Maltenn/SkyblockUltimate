package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;

/** One observation per local right-click on a placed block at its integer corner, with any
 * held item or an empty hand. Server acceptance is unknown. */
@Experimental
public record BlockUsed(String block, Vec3 position, long atMillis) implements Event {}
