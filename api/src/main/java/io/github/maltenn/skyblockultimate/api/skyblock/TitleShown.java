package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.Objects;

/** Plain server title or subtitle on Hypixel, timed by the session clock. Clears are omitted. */
@Experimental
public record TitleShown(String text, boolean subtitle, long atMillis) implements Event {
    public TitleShown {
        Objects.requireNonNull(text, "text");
    }
}
