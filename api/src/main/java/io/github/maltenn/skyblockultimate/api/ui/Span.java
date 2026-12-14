package io.github.maltenn.skyblockultimate.api.ui;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;

/**
 * A run of text with one style.
 *
 * @param color the run's colour, or {@code null} to use the text element's colour
 */
@Experimental
public record Span(String text, ColorRef color, boolean bold) {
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
