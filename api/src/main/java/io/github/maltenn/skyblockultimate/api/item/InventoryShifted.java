package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.Map;

/**
 * Net changes per price key across a screen, positive in and negative out.
 * Never a pickup; use it to match sack inserts and withdrawals made in menus.
 */
@Experimental
public record InventoryShifted(Map<String, Integer> net) implements Event {
    public InventoryShifted {
        net = Map.copyOf(net);
    }
}
