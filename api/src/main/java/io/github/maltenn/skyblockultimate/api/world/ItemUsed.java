package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;

/** Local right-click attempt in air or on a block. Does not imply server acceptance. */
@Experimental
public record ItemUsed(SkyblockItem item, Vec3 eye, Vec3 look, long atMillis, boolean sneaking) implements Event {
    public ItemUsed(SkyblockItem item, Vec3 eye, Vec3 look, long atMillis) {
        this(item, eye, look, atMillis, false);
    }
}
