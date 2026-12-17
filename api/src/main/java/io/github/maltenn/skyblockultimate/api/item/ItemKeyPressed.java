package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.List;
import java.util.Optional;

/** Plain stack text. A menu title identifies a hover, neither title nor item means typed input. */
@Experimental
public record ItemKeyPressed(String action, Optional<SkyblockItem> item, String name,
                             List<String> lore, Optional<String> menuTitle) implements Event {
    public ItemKeyPressed {
        lore = List.copyOf(lore);
    }
}
