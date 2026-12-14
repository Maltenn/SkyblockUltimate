package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.Objects;

/**
 * A chat line, as plain text without formatting, on Hypixel. For lines a feature recognises, prefer
 * a keyed pattern through {@link io.github.maltenn.skyblockultimate.api.text.ChatPatterns}, which
 * the data repository can correct; this event is for user-written rules and catch-all tools.
 */
@Experimental
public record ChatReceived(String text) implements Event {
    public ChatReceived {
        Objects.requireNonNull(text, "text");
    }
}
