package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.List;
import java.util.Objects;

/**
 * A chat line, as plain text without formatting, on Hypixel. For lines a feature recognises, prefer
 * a keyed pattern through {@link io.github.maltenn.skyblockultimate.api.text.ChatPatterns}, which
 * the data repository can correct. Hover details may be empty if the platform could not read them.
 */
@Experimental
public record ChatReceived(String text, List<String> hover) implements Event {
    public ChatReceived(String text) {
        this(text, List.of());
    }

    public ChatReceived {
        hover = hover == null ? List.of() : List.copyOf(hover);
        Objects.requireNonNull(text, "text");
    }
}
