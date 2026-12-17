package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;

/** Net loss across the player's inventory outside menus in one tick. Count is positive. */
@Experimental
public record ItemLost(String id, String priceKey, String name, int count) implements Event {
}
