package io.github.maltenn.skyblockultimate.core.ui;

/**
 * Measures text the way the platform will draw it. The platform implements it with the game's
 * font; tests use {@link FixedWidthMeasurer}.
 */
public interface TextMeasurer {
    /** Width of {@code text} at scale 1, in GUI pixels. */
    float width(String text, boolean bold);

    /** Height of one line at scale 1, in GUI pixels. */
    float lineHeight();
}
