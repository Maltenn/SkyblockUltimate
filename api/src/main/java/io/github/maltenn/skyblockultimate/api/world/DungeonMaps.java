package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.Optional;

/** Hotbar slot nine, client thread only. */
@Experimental
public interface DungeonMaps {
    /** Poll while at least one subscription is open. */
    default Subscription watch() { return () -> {}; }
    default Optional<MapPicture> latest() { return Optional.empty(); }
    default boolean available() { return false; }
}
