package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.Map;

/** First unobstructed reading and changes only. Boots 36, leggings 37, chest 38, head 39, offhand 40. */
@Experimental
public record WornSnapshot(Map<Integer, SkyblockItem> slots) implements Event {
    public WornSnapshot {
        slots = Map.copyOf(slots);
    }
}
