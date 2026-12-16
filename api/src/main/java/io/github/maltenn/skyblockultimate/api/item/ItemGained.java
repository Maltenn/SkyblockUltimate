package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;

/** Net gain across the player's inventory outside menus. Source unknown. Count is the delta. */
@Experimental
public record ItemGained(String id, String priceKey, String name, int count) implements Event {
}
