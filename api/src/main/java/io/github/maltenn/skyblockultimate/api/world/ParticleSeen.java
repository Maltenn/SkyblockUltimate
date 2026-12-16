package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;

/** A requested particle at creation, even when hidden by local render rules. */
@Experimental
public record ParticleSeen(String type, Vec3 position, long atMillis) implements Event {}
