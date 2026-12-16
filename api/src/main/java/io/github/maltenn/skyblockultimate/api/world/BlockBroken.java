package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;

/** Local client-predicted break with the original vanilla block id, not a server acknowledgement. */
@Experimental
public record BlockBroken(String block, Vec3 position, long atMillis) implements Event {}
