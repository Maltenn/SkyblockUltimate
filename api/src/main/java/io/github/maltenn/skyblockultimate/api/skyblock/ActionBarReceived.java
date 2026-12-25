package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.Objects;

/**
 * The line over the hotbar, as plain text, on SkyBlock. It comes about twice a second and mostly repeats, so it is
 * only posted while a feature listens. For the numbers in it (health, mana, skill XP) read their values instead.
 */
@Experimental
public record ActionBarReceived(String text) implements Event {
    public ActionBarReceived {
        Objects.requireNonNull(text, "text");
    }
}
