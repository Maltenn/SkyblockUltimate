package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.Optional;

/** Player slot 0..35. With no screen open, inScreen is false and slot is the selected hotbar index. */
@Experimental
public record SlotKeyPressed(int slot, Optional<SkyblockItem> item, boolean inScreen) implements Event {
}
