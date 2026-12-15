package io.github.maltenn.skyblockultimate.core.ui;

/**
 * Measures text the way the platform will draw it, with the same {@link TextStyle} (so the same
 * font) as the drawing call. The platform implements it with the game's font loader; tests use
 * {@link FixedWidthMeasurer}.
 */
public interface TextMeasurer {
    /** Width of {@code text} in this style, in GUI pixels. */
    float width(String text, TextStyle style);

    /** Width in body text at scale 1 ({@link TextStyle#of}), the older form. */
    default float width(String text, boolean bold) {
        return width(text, TextStyle.of(1, bold));
    }

    /** Height of one body line at scale 1, in GUI pixels. */
    float lineHeight();

    /** Height of one line in this style, in GUI pixels. */
    default float lineHeight(TextStyle style) {
        return lineHeight() * style.scale();
    }
}
