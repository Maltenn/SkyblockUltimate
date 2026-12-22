package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;

/** Local left-click attack at the feet of an entity. Server acceptance is unknown. */
@Experimental
public record EntityAttacked(int id, Vec3 position, long atMillis) implements Event {}
