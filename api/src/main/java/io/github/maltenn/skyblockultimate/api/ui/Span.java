package io.github.maltenn.skyblockultimate.api.ui;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;

/**
 * A run of text with one style.
 *
 * @param color the run's colour, or {@code null} to use the text element's colour
 * @param sensitive omit the text from diagnostic strings, including those of enclosing elements
 */
@Experimental
public record Span(String text, ColorRef color, boolean bold, boolean sensitive) {
    public Span(String text, ColorRef color, boolean bold) {
        this(text, color, bold, false);
    }

    @Override
    public String toString() {
        return "Span[text=" + (sensitive ? "<private>" : text) + ", color=" + color + ", bold=" + bold + "]";
    }

    public Span {
        Objects.requireNonNull(text);
    }

    public static Span of(String text) {
        return new Span(text, null, false);
    }

    public static Span of(String text, ColorRef color) {
        return new Span(text, color, false);
    }
}
