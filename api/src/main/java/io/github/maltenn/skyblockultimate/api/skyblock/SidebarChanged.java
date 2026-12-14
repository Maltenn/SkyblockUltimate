package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.Objects;

/** The sidebar's text changed while on SkyBlock. Values such as the purse have their own events. */
@Experimental
public record SidebarChanged(Sidebar sidebar) implements Event {
    public SidebarChanged {
        Objects.requireNonNull(sidebar, "sidebar");
    }
}
