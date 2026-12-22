package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.List;

/**
 * Local right click on an entity. One click may arrive twice. Server acceptance is unknown.
 *
 * @param position its feet
 * @param beside vanilla ids of the four blocks beside its feet: north, east, south, west
 */
@Experimental
public record EntityUsed(int id, Vec3 position, List<String> beside, long atMillis) implements Event {
    public EntityUsed {
        beside = List.copyOf(beside);
    }
}
